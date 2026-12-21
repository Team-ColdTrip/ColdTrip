package com.ssafy.coldtrip.trip;

import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class TripDto {
    private TripDto() { }

    public record Create(String title, SimulationRequest request) { }
    public record Rename(String title, Integer version) { }
    public record Update(String title, SimulationRequest request, Integer version) { }
    public record Summary(long id, String title, int version, LocalDateTime createdAt) { }
    public record Detail(long id, String title, int version, LocalDateTime createdAt,
                         SimulationRequest request, SimulationResponse report, Status status) { }
    public enum Status { CURRENT, STALE, UNKNOWN }

    // 예보나 환율이 바뀌어도 판정 등급은 같을 수 있어 실제 계산에 사용한 값도 보관한다.
    public record Result(SimulationResponse report, double temperature, BigDecimal usdPerJpy) {
        Status compare(Result latest) {
            if (report.degradedMode() || latest.report.degradedMode()) {
                return Status.UNKNOWN;
            }
            boolean sameRate = usdPerJpy == null ? latest.usdPerJpy == null
                    : latest.usdPerJpy != null && usdPerJpy.compareTo(latest.usdPerJpy) == 0;
            return temperature == latest.temperature && sameRate && report.equals(latest.report)
                    ? Status.CURRENT : Status.STALE;
        }
    }
}
