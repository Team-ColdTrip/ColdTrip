package com.ssafy.coldtrip.report.service;

import com.ssafy.coldtrip.ai.service.RegulationRetriever;
import com.ssafy.coldtrip.ai.service.RegulationSource;
import com.ssafy.coldtrip.ai.service.ReportAnswer;
import com.ssafy.coldtrip.ai.service.ReportFacts;
import com.ssafy.coldtrip.ai.service.ReportNarration;
import com.ssafy.coldtrip.ai.service.ReportNarrationContext;
import com.ssafy.coldtrip.ai.service.ReportNarrator;
import com.ssafy.coldtrip.ai.service.ReportQuestionContext;
import com.ssafy.coldtrip.report.dto.ReportDto;
import com.ssafy.coldtrip.simulation.domain.TemperatureConditions;
import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import com.ssafy.coldtrip.simulation.service.SimulateTrip;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Java가 여정을 다시 계산해 사실을 만들고, 모델은 그 사실과 검색된 출처 안에서만 설명한다. */
@Service
public class ReportService {
    private static final Logger log = LoggerFactory.getLogger(ReportService.class);
    private static final Pattern NUMBER = Pattern.compile("(?<!\\d)[−-]?\\d+(?:\\.\\d+)?");
    private static final Map<String, String> MEDICINE_NAMES = Map.of(
            "tirzepatide", "마운자로·젭바운드",
            "semaglutide", "위고비·오젬픽",
            "insulin", "인슐린 주사펜",
            "other", "기타 냉장 주사제");
    private static final Map<String, String> CITY_NAMES = Map.of(
            "BUSAN", "부산", "FUKUOKA", "후쿠오카", "TOKYO", "도쿄",
            "OSAKA", "오사카", "BANGKOK", "방콕", "PARIS", "파리");

    private final SimulateTrip simulate;
    private final RegulationRetriever regulations;
    private final ReportNarrator narrator;
    private final GearCatalog gears;
    private final Duration timeout;

    public ReportService(SimulateTrip simulate, RegulationRetriever regulations, ReportNarrator narrator,
                         GearCatalog gears, @Value("${coldtrip.report.timeout:10s}") Duration timeout) {
        this.simulate = simulate;
        this.regulations = regulations;
        this.narrator = narrator;
        this.gears = gears;
        this.timeout = timeout;
    }

    /** 여정을 서버에서 다시 계산하고 AI 진단·장비 추천·액션·체크리스트를 돌려준다. */
    public ReportDto.Advice advice(ReportDto.Request body) {
        if (body == null || body.plan() == null) {
            throw new IllegalArgumentException("리포트를 계산할 여정이 필요합니다.");
        }
        SimulationRequest plan = body.plan();
        String medicine = medicineId(body.medicine());
        String cooler = coolerId(body.cooler());
        SimulationResponse report = simulate.simulate(plan);
        ReportDto.Metrics metrics = metrics(plan, report);
        String recommended = gears.recommendedId(metrics.totalMinutes());
        ReportDto.GearAdvice gear = gearAdvice(cooler, recommended);
        ReportFacts facts = facts(plan, medicine, body.opened(), body.quantity(), cooler, report, metrics);
        List<RegulationSource> sources = sources(facts, plan.schedule() == null
                ? "이동 중 냉장 의약품 보관 온도와 동결 예방" : "여정 중 냉장 의약품 보관과 기내 반입");
        Explanation explanation = explain(facts, sources, plan);
        return new ReportDto.Advice(explanation.status(), explanation.diagnosis(), explanation.sources(),
                actions(cooler, facts, recommended), checklist(plan, cooler), gear, metrics, explanation.guide());
    }

    /** 같은 사실과 출처로 질문에 답한다. 모델을 쓸 수 없거나 검증을 통과하지 못하면 결정론적 문구를 쓴다. */
    public ReportDto.Answer answer(ReportDto.QuestionRequest body) {
        if (body == null || body.plan() == null || body.question() == null || body.question().isBlank()
                || body.question().length() > 300) {
            throw new IllegalArgumentException("질문과 여정을 확인해 주세요.");
        }
        SimulationRequest plan = body.plan();
        String medicine = medicineId(body.medicine());
        String cooler = coolerId(body.cooler());
        SimulationResponse report = simulate.simulate(plan);
        ReportDto.Metrics metrics = metrics(plan, report);
        ReportFacts facts = facts(plan, medicine, body.opened(), body.quantity(), cooler, report, metrics);
        List<RegulationSource> sources = sources(facts, body.question());
        Optional<ReportAnswer> generated = answerWithinDeadline(facts, body.question(), sources);
        if (generated.isPresent() && validAnswer(generated.get(), facts, sources, plan)) {
            return new ReportDto.Answer(ReportDto.Status.OK, generated.get().answer().strip(),
                    sources.stream().filter(source -> generated.get().sourceIds().contains(source.id())).toList());
        }
        return new ReportDto.Answer(ReportDto.Status.FALLBACK, deterministicAnswer(facts, body.question()), sources);
    }

    private List<RegulationSource> sources(ReportFacts facts, String question) {
        try {
            List<RegulationSource> found = regulations.retrieve("의약품 운반 중 온도 관리와 보관 " + question
                    + " " + facts.medicineName() + (facts.opened() ? " 개봉" : " 미개봉")
                    + " " + facts.coolerName() + (facts.includesFlight() ? " 항공 운송" : " 지상 이동")
                    + (facts.freezeRisk() ? " 동결 예방" : "") + (facts.heatRisk() ? " 고온 노출" : ""), facts.cityCode());
            return found == null ? List.of() : found;
        } catch (RuntimeException exception) {
            return List.of();
        }
    }

    private ReportDto.Metrics metrics(SimulationRequest plan, SimulationResponse report) {
        List<TemperatureSample> samples = report.samples() == null ? List.of() : report.samples();
        int total = samples.isEmpty() ? 0 : samples.get(samples.size() - 1).elapsedMinutes();
        int halfMinutes = plan.conditions().halfMinutes();
        return new ReportDto.Metrics(total,
                roundedExposureMinutes(samples, 8.0, halfMinutes, true),
                roundedExposureMinutes(samples, 0.0, halfMinutes, false),
                report.airportMarginMin(), report.minTempC(), report.maxTempC(), report.freezeRisk(),
                report.heatRisk(), report.customsApplicable(), report.customsCompliant(), report.degradedMode());
    }

    /** 각 샘플 구간의 지수 곡선과 기준 교차 시각을 계산해 합산한 뒤 한 번만 반올림한다. */
    private static int roundedExposureMinutes(List<TemperatureSample> samples, double threshold,
                                              int halfMinutes, boolean above) {
        if (samples == null || samples.size() < 2 || halfMinutes <= 0) {
            return 0;
        }
        double minutes = 0;
        for (int index = 0; index + 1 < samples.size(); index++) {
            TemperatureSample current = samples.get(index);
            TemperatureSample next = samples.get(index + 1);
            int span = next.elapsedMinutes() - current.elapsedMinutes();
            if (span <= 0 || !Double.isFinite(current.temperatureC()) || !Double.isFinite(next.temperatureC())) {
                continue;
            }
            minutes += segmentExposureMinutes(current.temperatureC(), next.temperatureC(), span,
                    halfMinutes, threshold, above);
        }
        return (int) Math.round(minutes);
    }

    private static double segmentExposureMinutes(double start, double end, int minutes, int halfMinutes,
                                                 double threshold, boolean above) {
        if (above) {
            if (start >= threshold && end >= threshold) {
                return start > threshold || end > threshold ? minutes : 0;
            }
            if (start <= threshold && end <= threshold) {
                return 0;
            }
        } else {
            if (start <= threshold && end <= threshold) {
                return start < threshold || end < threshold ? minutes : 0;
            }
            if (start >= threshold && end >= threshold) {
                return 0;
            }
        }

        double k = Math.log(2) / halfMinutes;
        double ratio = Math.exp(-k * minutes);
        double denominator = -Math.expm1(-k * minutes);
        if (denominator <= 0) {
            return 0;
        }
        double target = (end - start * ratio) / denominator;
        if (!Double.isFinite(target)) {
            return 0;
        }

        double crossing;
        if (above) {
            if (target > threshold) {
                double numerator = target - start;
                double divisor = target - threshold;
                if (numerator <= 0 || divisor <= 0) {
                    return 0;
                }
                crossing = Math.log(numerator / divisor) / k;
                return clamp(minutes - crossing, minutes);
            }
            double numerator = start - target;
            double divisor = threshold - target;
            if (numerator <= 0 || divisor <= 0) {
                return 0;
            }
            crossing = Math.log(numerator / divisor) / k;
            return clamp(crossing, minutes);
        }

        if (target < threshold) {
            double numerator = start - target;
            double divisor = threshold - target;
            if (numerator <= 0 || divisor <= 0) {
                return 0;
            }
            crossing = Math.log(numerator / divisor) / k;
            return clamp(minutes - crossing, minutes);
        }
        double numerator = target - start;
        double divisor = target - threshold;
        if (numerator <= 0 || divisor <= 0) {
            return 0;
        }
        crossing = Math.log(numerator / divisor) / k;
        return clamp(crossing, minutes);
    }

    private static double clamp(double value, int maximum) {
        return Math.max(0, Math.min(maximum, value));
    }

    private ReportFacts facts(SimulationRequest plan, String medicine, boolean opened, int quantity, String cooler,
                              SimulationResponse report, ReportDto.Metrics metrics) {
        int safeQuantity = Math.max(1, Math.min(99, quantity));
        String cityCode = plan.cityCode().name();
        String gearName = gearName(cooler);
        return new ReportFacts(cityCode, CITY_NAMES.getOrDefault(cityCode, cityCode), plan.mode().name(), medicine,
                MEDICINE_NAMES.getOrDefault(medicine, MEDICINE_NAMES.get("other")), opened, safeQuantity, cooler,
                gearName, report.verdict().name(), report.minTempC(), report.maxTempC(), report.airportMarginMin(),
                report.freezeRisk(), report.heatRisk(), report.customsApplicable(), report.customsCompliant(),
                report.degradedMode(), metrics.totalMinutes(), metrics.above8Minutes(), metrics.freezeMinutes(),
                plan.schedule() != null, plan.route().itinerary().stops().size());
    }

    private String gearName(String cooler) {
        return "custom".equals(cooler) ? "직접 설정한 냉매"
                : gears.find(cooler).map(GearCatalog.Gear::shortName).orElse(cooler);
    }

    private ReportDto.GearAdvice gearAdvice(String cooler, String recommendedId) {
        List<ReportDto.GearOption> options = gears.all().stream()
                .map(gear -> new ReportDto.GearOption(gear.id(), gear.name(), gear.shortName(), gear.description(),
                        gear.badge(), gear.securityRule(), gear.prosCons(), gear.id().equals(recommendedId)))
                .toList();
        String current = gearName(cooler);
        String target = gears.find(recommendedId).map(GearCatalog.Gear::shortName).orElse(recommendedId);
        String reason = gears.find(recommendedId).map(GearCatalog.Gear::prosCons).orElse("");
        String summary = cooler.equals(recommendedId)
                ? "현재 " + current + "을 쓰고 있어요. " + reason
                : "현재 " + current + " 대신 " + target + "을 추천해요. " + reason;
        return new ReportDto.GearAdvice(recommendedId, summary, options);
    }

    private List<ReportDto.Action> actions(String cooler, ReportFacts facts, String recommendedId) {
        List<ReportDto.Action> actions = new ArrayList<>();
        boolean protectedGear = "medical".equals(cooler) || "tumbler".equals(cooler);
        if (!"SAFE".equals(facts.verdict()) && !protectedGear) {
            boolean tumbler = "tumbler".equals(recommendedId);
            actions.add(new ReportDto.Action("act-gear",
                    tumbler ? "휴대용 보냉 텀블러·미니 냉장통으로 바꾸기" : "의료용 보냉 파우치로 바꾸기",
                    tumbler ? "장거리 일정에 맞춘 보냉 조건으로 다시 계산" : "의료용 냉매 조건으로 다시 계산",
                    "switch_gear", recommendedId));
        }
        if (!"SAFE".equals(facts.verdict()) && (facts.heatRisk() || facts.above8Minutes() > 0)) {
            actions.add(new ReportDto.Action("act-trim", "야외 관광 시간 1시간 줄이기",
                    "야외 체류를 줄인 조건으로 다시 계산", "trim_outdoor", "60"));
        }
        return actions;
    }

    private List<ReportDto.ChecklistItem> checklist(SimulationRequest plan, String cooler) {
        if (plan.schedule() == null) {
            return List.of(
                    new ReportDto.ChecklistItem("chk-route", "이동 중 대기 시간과 경유지 체류 시간이 빠지지 않았는지 확인하세요.", true),
                    new ReportDto.ChecklistItem("chk-gear", "출발 전에 제품 보관 안내와 보냉 장비의 사용 조건을 확인하세요.", true),
                    new ReportDto.ChecklistItem("chk-end", "도착지에서 바로 보관할 수 있는지 미리 확인하세요.", false));
        }
        boolean domestic = "BUSAN".equals(plan.cityCode().name());
        String security = gears.find(cooler).map(GearCatalog.Gear::securityRule)
                .orElse("보냉 장비의 공항 반입 규정을 확인하세요.");
        boolean batteryOrIce = "ice".equals(cooler) || "tumbler".equals(cooler);
        return List.of(
                new ReportDto.ChecklistItem("chk-carryon",
                        "위탁 수하물은 온도 변화와 분실 위험이 있어요. 약을 기내 가방에 넣을 수 있는지 항공사 안내를 확인하세요.", true),
                new ReportDto.ChecklistItem("chk-doc",
                        domestic ? "처방전이나 약국 봉투 등 약을 확인할 수 있는 자료를 챙겨 주세요."
                                : "공항·세관 확인에 대비해 영문 처방전이나 의사 소견서가 필요한지 미리 확인하세요.",
                        !domestic),
                new ReportDto.ChecklistItem("chk-sec", security, batteryOrIce),
                new ReportDto.ChecklistItem("chk-fridge",
                        "숙소 냉장고에 보관할 수 있는지 확인하고, 약이 냉각판에 닿지 않게 문 쪽에 두세요.", false));
    }

    private Explanation explain(ReportFacts facts, List<RegulationSource> sources, SimulationRequest plan) {
        CompletableFuture<Optional<ReportNarration>> future = null;
        try {
            future = CompletableFuture.supplyAsync(
                    () -> narrator.diagnose(new ReportNarrationContext(facts, sources)));
            Optional<ReportNarration> narration = future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (narration.isPresent() && validDiagnosis(narration.get(), facts, sources, plan)) {
                return new Explanation(ReportDto.Status.OK, narration.get().diagnosis().strip(),
                        narration.get().guide(), sources.stream().filter(source -> narration.get().sourceIds().contains(source.id())).toList());
            }
            if (narration.isPresent()) {
                log.info("Report diagnosis rejected by validation");
            }
        } catch (TimeoutException exception) {
            // 시간 예산을 넘기면 결정론적 문구를 쓰고 남은 모델 호출을 취소한다.
            if (future != null) future.cancel(true);
        } catch (ExecutionException | RuntimeException exception) {
            // 모델 오류도 같은 폴백으로 처리한다.
        } catch (InterruptedException exception) {
            if (future != null) future.cancel(true);
            Thread.currentThread().interrupt();
        }
        return new Explanation(ReportDto.Status.FALLBACK, deterministicDiagnosis(facts), null, sources);
    }

    private Optional<ReportAnswer> answerWithinDeadline(ReportFacts facts, String question,
                                                        List<RegulationSource> sources) {
        CompletableFuture<Optional<ReportAnswer>> future = null;
        try {
            future = CompletableFuture.supplyAsync(
                    () -> narrator.answer(new ReportQuestionContext(facts, question, sources)));
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            if (future != null) future.cancel(true);
            return Optional.empty();
        } catch (ExecutionException | RuntimeException exception) {
            return Optional.empty();
        } catch (InterruptedException exception) {
            if (future != null) future.cancel(true);
            Thread.currentThread().interrupt();
            return Optional.empty();
        }
    }

    private boolean validDiagnosis(ReportNarration narration, ReportFacts facts, List<RegulationSource> sources,
                                   SimulationRequest plan) {
        String text = narration.diagnosis();
        String guide = narration.guide();
        if (guide != null && (!validText(guide, 350) || outsideScope(guide)
                || !numbersAllowed(guide, allowedNumbers(facts, sources, plan)))) return false;
        return validText(text, 500) && !outsideScope(text)
                && numbersAllowed(text, allowedNumbers(facts, sources, plan))
                && sourcesAllowed(narration.sourceIds(), sources);
    }

    private static boolean outsideScope(String text) {
        return text.contains("왕복") || text.contains("공항 여유") || text.contains("수속 여유");
    }

    private boolean validAnswer(ReportAnswer answer, ReportFacts facts, List<RegulationSource> sources,
                                SimulationRequest plan) {
        String text = answer.answer();
        return validText(text, 600) && !outsideScope(text)
                && numbersAllowed(text, allowedNumbers(facts, sources, plan))
                && sourcesAllowed(answer.sourceIds(), sources);
    }

    private static boolean validText(String text, int maxLength) {
        return text != null && !text.isBlank() && text.length() <= maxLength && hasHangul(text);
    }

    private static boolean sourcesAllowed(List<String> ids, List<RegulationSource> sources) {
        if (sources == null || sources.isEmpty() || ids == null || ids.isEmpty()) {
            return false;
        }
        return ids.stream().allMatch(id -> sources.stream().anyMatch(source -> source.id().equals(id)));
    }

    private static boolean hasHangul(String text) {
        return text.codePoints().anyMatch(code -> code >= 0xAC00 && code <= 0xD7A3);
    }

    /** 모델이 쓴 숫자가 Java 계산값·보관 조건·출처·장비 안내에 실제로 있는 값인지 확인한다. */
    private Set<String> allowedNumbers(ReportFacts facts, List<RegulationSource> sources, SimulationRequest plan) {
        Set<String> allowed = new HashSet<>();
        addValue(allowed, facts.quantity());
        addValue(allowed, facts.minTempC());
        addValue(allowed, facts.maxTempC());
        addValue(allowed, facts.stopCount());
        if (facts.includesFlight()) addValue(allowed, facts.airportMarginMin());
        addValue(allowed, facts.totalMinutes());
        addValue(allowed, facts.above8Minutes());
        addValue(allowed, facts.freezeMinutes());
        TemperatureConditions conditions = plan.conditions();
        addValue(allowed, conditions.initialC());
        addValue(allowed, conditions.lowerC());
        addValue(allowed, conditions.upperC());
        addValue(allowed, conditions.packC());
        addValue(allowed, conditions.packMinutes());
        addValue(allowed, conditions.halfMinutes());
        for (RegulationSource source : sources) {
            addNumbers(allowed, source.title());
            addNumbers(allowed, source.excerpt());
        }
        for (GearCatalog.Gear gear : gears.all()) {
            addNumbers(allowed, gear.description());
            addNumbers(allowed, gear.securityRule());
            addNumbers(allowed, gear.prosCons());
        }
        return allowed;
    }

    private static void addValue(Set<String> allowed, double value) {
        allowed.add(format1(value));
        allowed.add(String.format(Locale.ROOT, "%.2f", value));
        allowed.add(String.valueOf(value));
        if (value == Math.rint(value)) {
            allowed.add(String.valueOf((long) value));
        }
    }

    private static void addNumbers(Set<String> allowed, String text) {
        if (text == null) {
            return;
        }
        Matcher matcher = NUMBER.matcher(text);
        while (matcher.find()) {
            String token = normalizeNumber(matcher.group());
            allowed.add(token);
            if (token.endsWith(".0")) {
                allowed.add(token.substring(0, token.length() - 2));
            }
        }
    }

    private static boolean numbersAllowed(String text, Set<String> allowed) {
        Matcher matcher = NUMBER.matcher(text);
        while (matcher.find()) {
            if (!allowed.contains(normalizeNumber(matcher.group()))) {
                return false;
            }
        }
        return true;
    }

    private static String normalizeNumber(String token) {
        return token.replace('−', '-');
    }

    private static String medicineId(String value) {
        return value != null && MEDICINE_NAMES.containsKey(value) ? value : "other";
    }

    private static String coolerId(String value) {
        return value != null && Set.of("none", "ice", "medical", "tumbler", "custom").contains(value) ? value : "ice";
    }

    private static String format1(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String deterministicDiagnosis(ReportFacts facts) {
        String range = format1(facts.minTempC()) + "~" + format1(facts.maxTempC()) + "℃";
        return facts.cityName() + " 여정의 예상 약 온도는 " + range + "입니다. "
                + ("SAFE".equals(facts.verdict()) ? "냉장 구간과 보냉 조건을 출발 전에 확인해 주세요."
                : "계산 조건과 아래 체크리스트를 다시 확인해 주세요.");
    }

    private static String deterministicAnswer(ReportFacts facts, String question) {
        String q = question.toLowerCase(Locale.ROOT);
        if (q.contains("위탁") || q.contains("수하물") || q.contains("부치")) {
            return "위탁 수하물은 온도 변화와 분실 위험이 있어요. 약을 기내 가방에 넣을 수 있는지 "
                    + "항공사 규정을 확인하세요.";
        }
        if (q.contains("숙소") || q.contains("호텔") || q.contains("냉장")) {
            return "호텔 냉장고는 설정 온도가 낮을 수 있어요. 약을 문 쪽 선반에 두고, "
                    + "숙소에 보관 가능한지 확인하세요.";
        }
        if (q.contains("개봉") || q.contains("상온") || q.contains("며칠") || q.contains("쓰던")) {
            return "새 약은 2~8℃ 냉장이 필요하고, 이미 쓰기 시작한 약의 상온 보관 기한은 제품 안내와 처방전을 확인해 주세요.";
        }
        if (q.contains("보안") || q.contains("아이스팩") || q.contains("젤") || q.contains("배터리")) {
            return "검색대에서 냉장 보관이 필요한 주사제와 보냉팩이라고 먼저 알리고, "
                    + "아이스팩·의약품 기내 반입 기준은 항공사와 공항 안내를 확인하세요.";
        }
        return "현재 " + facts.cityName() + " 일정은 예상 약 온도 " + format1(facts.minTempC()) + "~"
                + format1(facts.maxTempC()) + "℃로 계산됐어요. 이동 시간과 보냉 장비를 다시 확인해 주세요.";
    }

    private record Explanation(ReportDto.Status status, String diagnosis, String guide, List<RegulationSource> sources) { }
}
