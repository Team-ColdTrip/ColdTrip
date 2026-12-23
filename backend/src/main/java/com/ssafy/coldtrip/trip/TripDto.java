package com.ssafy.coldtrip.trip;

import com.ssafy.coldtrip.simulation.domain.TemperatureSample;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

public final class TripDto {
    private TripDto() { }

    /** 리포트에 필요한 약·장비 선택. 기존 저장본에서는 null을 허용한다. */
    public record Personalization(String medicine, Boolean opened, Integer quantity, String cooler) {
        public Personalization {
            if (quantity != null && (quantity < 1 || quantity > 99)) {
                throw new IllegalArgumentException("약 수량은 1~99개여야 합니다.");
            }
        }
    }

    public record Create(String title, SimulationRequest request, Personalization personalization) {
        public Create(String title, SimulationRequest request) {
            this(title, request, null);
        }
    }
    public record Rename(String title, Integer version) { }
    public record Update(String title, SimulationRequest request, Integer version, Personalization personalization) {
        public Update(String title, SimulationRequest request, Integer version) {
            this(title, request, version, null);
        }
    }
    public record Summary(long id, String title, int version, LocalDateTime createdAt) { }
    public record Detail(long id, String title, int version, LocalDateTime createdAt,
                         SimulationRequest request, SimulationResponse report, Status status,
                         Personalization personalization) { }
    public enum Status { CURRENT, STALE, UNKNOWN }

    // 예변이나 환율이 바뀌어도 판정 등급은 같을 수 있어 실제 계산에 사용한 값도 보관한다.
    public record Result(SimulationResponse report, double temperature, BigDecimal usdPerJpy) {
        private static final double TEMPERATURE_EPSILON = 1e-9;

        Status compare(Result latest) {
            if (report.degradedMode() || latest.report.degradedMode()) {
                return Status.UNKNOWN;
            }
            boolean sameRate = usdPerJpy == null ? latest.usdPerJpy == null
                    : latest.usdPerJpy != null && usdPerJpy.compareTo(latest.usdPerJpy) == 0;
            return close(temperature, latest.temperature) && sameRate && sameReport(report, latest.report)
                    ? Status.CURRENT : Status.STALE;
        }

        private static boolean sameReport(SimulationResponse left, SimulationResponse right) {
            if (left == right) return true;
            if (left == null || right == null) return false;
            return left.verdict() == right.verdict()
                    && Objects.equals(left.arrivalAt(), right.arrivalAt())
                    && left.airportMarginMin() == right.airportMarginMin()
                    && left.airportRisk() == right.airportRisk()
                    && left.freezeRisk() == right.freezeRisk()
                    && left.belowRange() == right.belowRange()
                    && left.heatRisk() == right.heatRisk()
                    && close(left.minTempC(), right.minTempC())
                    && close(left.maxTempC(), right.maxTempC())
                    && sameSamples(left.samples(), right.samples())
                    && left.customsApplicable() == right.customsApplicable()
                    && left.customsCompliant() == right.customsCompliant()
                    && left.degradedMode() == right.degradedMode()
                    && sameWeather(left.weather(), right.weather())
                    && sameReport(left.before(), right.before());
        }

        private static boolean sameSamples(List<TemperatureSample> left, List<TemperatureSample> right) {
            if (left == right) return true;
            if (left == null || right == null || left.size() != right.size()) return false;
            for (int index = 0; index < left.size(); index++) {
                TemperatureSample a = left.get(index);
                TemperatureSample b = right.get(index);
                if (a == b) continue;
                if (a == null || b == null
                        || a.elapsedMinutes() != b.elapsedMinutes()
                        || !close(a.temperatureC(), b.temperatureC())) {
                    return false;
                }
            }
            return true;
        }

        private static boolean sameWeather(SimulationResponse.Weather left, SimulationResponse.Weather right) {
            if (left == right) return true;
            if (left == null || right == null) return false;
            return left.degradedMode() == right.degradedMode()
                    && close(left.temperatureCelsius(), right.temperatureCelsius());
        }

        private static boolean close(double left, double right) {
            return Double.isFinite(left) && Double.isFinite(right)
                    && Math.abs(left - right) <= TEMPERATURE_EPSILON;
        }
    }
}
