package com.ssafy.coldtrip.ai.service;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import com.ssafy.coldtrip.ai.dto.BriefingDto;
import com.ssafy.coldtrip.ai.plan.TripPlanRepository;
import com.ssafy.coldtrip.ai.tool.ReevaluateColdChainRouteTool;
import com.ssafy.coldtrip.ai.tool.SearchAlternativePlacesTool;
import com.ssafy.coldtrip.ai.tool.SpotCandidate;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 후보 검색, Java 재평가, 규정 검색, AI 설명을 정해진 순서와 시간 안에 조정한다. */
@Service
public class RouteCoachService {
    private static final int MAX_REASON_LENGTH = 200;
    private static final String FALLBACK_REASON =
            "AI 설명을 표시할 수 없습니다. 서버가 다시 계산한 변경 전후 결과를 확인해 주세요.";
    private static final String NO_SOURCE_REASON =
            "이 도시에 적용되는 공식 규정 근거를 찾지 못했습니다. 현지 규정은 별도로 확인하고 서버 계산 결과를 참고해 주세요.";
    private final TripPlanRepository plans;
    private final SearchAlternativePlacesTool search;
    private final ReevaluateColdChainRouteTool reevaluate;
    private final RegulationRetriever regulations;
    private final RouteCoachNarrator narrator;
    private final Duration timeout;

    public RouteCoachService(TripPlanRepository plans, SearchAlternativePlacesTool search,
            ReevaluateColdChainRouteTool reevaluate, RegulationRetriever regulations,
            RouteCoachNarrator narrator,
            @Value("${coldtrip.route-coach.timeout:10s}") Duration timeout) {
        this.plans = plans;
        this.search = search;
        this.reevaluate = reevaluate;
        this.regulations = regulations;
        this.narrator = narrator;
        this.timeout = timeout;
    }

    public BriefingDto.Response brief(long ownerId, long planId, BriefingDto.Request body) {
        long deadlineNanos = System.nanoTime() + timeout.toNanos();
        var plan = plans.findOwned(planId, ownerId);
        if (plan == null) {
            throw new Failure(404, "ERR_NOT_FOUND", "해당 여행 계획을 찾을 수 없습니다.");
        }
        if (plan.version() != body.planVersion()) {
            throw new Failure(409, "ERR_OPTIMISTIC_LOCK_CONFLICT",
                    "계획이 변경되었습니다. 다시 조회해 주세요.");
        }

        List<SpotCandidate> found = search.search(plan, body.replaceStopIndex());
        if (found.isEmpty()) {
            SimulationResponse original = reevaluate.calculateOriginal(plan);
            return new BriefingDto.Response(BriefingDto.Status.NO_CANDIDATES, List.of(), original,
                    "같은 도시에서 교체할 수 있는 실내 후보가 없습니다.", List.of(), plan.inputType());
        }

        SpotCandidate selected = found.get(0);
        SimulationResponse comparison = reevaluate.reevaluate(
                plan, body.replaceStopIndex(), found, selected.placeId());
        Explanation explanation = explainWithinDeadline(
                body.question(), plan, selected, comparison, deadlineNanos);
        return new BriefingDto.Response(explanation.ok() ? BriefingDto.Status.OK : BriefingDto.Status.FALLBACK,
                found.stream().map(RouteCoachService::candidate).toList(), comparison,
                explanation.reason(), explanation.sources(), plan.inputType());
    }

    private Explanation explainWithinDeadline(String question, com.ssafy.coldtrip.ai.plan.TripPlanSnapshot plan,
            SpotCandidate selected, SimulationResponse comparison, long deadlineNanos) {
        long remainingNanos = deadlineNanos - System.nanoTime();
        if (remainingNanos <= 0) {
            return fallback(List.of());
        }
        CompletableFuture<Explanation> future = CompletableFuture.supplyAsync(() -> explain(
                question, plan, selected, comparison, deadlineNanos));
        try {
            return future.get(remainingNanos, TimeUnit.NANOSECONDS);
        } catch (TimeoutException exception) {
            future.cancel(true);
            return fallback(List.of());
        } catch (ExecutionException exception) {
            return fallback(List.of());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return fallback(List.of());
        }
    }

    private Explanation explain(String question, com.ssafy.coldtrip.ai.plan.TripPlanSnapshot plan,
            SpotCandidate selected, SimulationResponse comparison, long deadlineNanos) {
        List<RegulationSource> sources;
        try {
            sources = regulations.retrieve(question, plan.request().cityCode().name());
        } catch (RuntimeException exception) {
            return noSource();
        }
        if (deadlineNanos - System.nanoTime() <= 0) {
            return fallback(sources);
        }
        if (sources.isEmpty()) {
            return noSource();
        }

        try {
            var narration = narrator.explain(new NarrationContext(question, plan, selected, comparison, sources));
            if (narration.isEmpty()) {
                return fallback(sources);
            }
            var normalized = normalized(narration.get());
            if (!valid(normalized, selected, sources)) {
                return fallback(sources);
            }
            return new Explanation(true, normalized.reason(), sources);
        } catch (RuntimeException exception) {
            return fallback(sources);
        }
    }

    private static RouteCoachNarration normalized(RouteCoachNarration narration) {
        if (narration == null || narration.reason() == null) {
            return narration;
        }
        String reason = narration.reason().strip();
        if (reason.codePointCount(0, reason.length()) < MAX_REASON_LENGTH) {
            return new RouteCoachNarration(narration.placeId(), narration.sourceIds(), reason);
        }
        int end = reason.offsetByCodePoints(0, MAX_REASON_LENGTH - 4);
        String clipped = reason.substring(0, end).stripTrailing() + "...";
        return new RouteCoachNarration(narration.placeId(), narration.sourceIds(), clipped);
    }

    private static boolean valid(RouteCoachNarration narration, SpotCandidate selected,
            List<RegulationSource> sources) {
        if (narration == null || narration.placeId() != selected.placeId() || narration.reason() == null
                || narration.reason().isBlank() || narration.reason().length() >= MAX_REASON_LENGTH
                || narration.reason().codePoints().anyMatch(Character::isDigit)
                || narration.reason().codePoints().noneMatch(RouteCoachService::isHangul)
                || narration.sourceIds() == null || narration.sourceIds().isEmpty()) {
            return false;
        }
        Set<String> allowed = new HashSet<>(sources.stream().map(RegulationSource::id).toList());
        return narration.sourceIds().stream().allMatch(allowed::contains);
    }

    private static Explanation fallback(List<RegulationSource> sources) {
        return new Explanation(false, FALLBACK_REASON, sources);
    }

    private static Explanation noSource() {
        return new Explanation(false, NO_SOURCE_REASON, List.of());
    }

    private static boolean isHangul(int codePoint) {
        return Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.HANGUL;
    }

    private static BriefingDto.Candidate candidate(SpotCandidate place) {
        return new BriefingDto.Candidate(place.placeId(), place.title(), place.latitude(), place.longitude());
    }

    private record Explanation(boolean ok, String reason, List<RegulationSource> sources) {
    }

    public static final class Failure extends RuntimeException {
        private final int status;
        private final String code;

        Failure(int status, String code, String message) {
            super(message);
            this.status = status;
            this.code = code;
        }

        public int status() {
            return status;
        }

        public String code() {
            return code;
        }
    }
}
