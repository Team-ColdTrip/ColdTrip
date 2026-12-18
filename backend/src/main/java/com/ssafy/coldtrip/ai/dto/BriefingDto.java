package com.ssafy.coldtrip.ai.dto;

import java.util.List;

import com.ssafy.coldtrip.ai.plan.TripPlanSnapshot.InputType;
import com.ssafy.coldtrip.ai.service.RegulationSource;
import com.ssafy.coldtrip.simulation.dto.SimulationResponse;

public final class BriefingDto {
    private BriefingDto() {
    }

    /** 클라이언트가 계획 번호와 버전을 고정하고 교체할 경유지만 지정한다. */
    public record Request(String question, Integer replaceStopIndex, Integer planVersion) {
        public Request {
            if (question == null || question.isBlank() || question.length() > 300
                    || replaceStopIndex == null || replaceStopIndex < 0
                    || planVersion == null || planVersion < 0) {
                throw new IllegalArgumentException("질문, 교체할 경유지 번호와 계획 버전을 확인해 주세요.");
            }
            question = question.strip();
        }
    }

    public record Candidate(long placeId, String title, double latitude, double longitude) {
    }

    public record Response(Status status, List<Candidate> candidates, SimulationResponse comparison,
                           String reason, List<RegulationSource> sources, InputType inputType) {
    }

    public enum Status {
        OK,
        NO_CANDIDATES,
        FALLBACK
    }
}
