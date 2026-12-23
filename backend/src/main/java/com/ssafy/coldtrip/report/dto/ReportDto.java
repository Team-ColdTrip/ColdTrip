package com.ssafy.coldtrip.report.dto;

import com.ssafy.coldtrip.ai.service.RegulationSource;
import com.ssafy.coldtrip.simulation.dto.SimulationRequest;
import java.util.List;

/** 리포트 화면의 AI 진단·장비 추천·체크리스트·질문 응답 계약. */
public final class ReportDto {
    private ReportDto() { }

    public enum Status { OK, FALLBACK }

    /** 클라이언트가 계산한 여정과 약·장비 선택을 그대로 받아 서버가 다시 계산한다. */
    public record Request(SimulationRequest plan, String medicine, boolean opened, int quantity, String cooler) { }

    public record QuestionRequest(SimulationRequest plan, String medicine, boolean opened, int quantity,
                                  String cooler, String question) { }

    public record Action(String id, String label, String impactPreview, String kind, String payload) { }

    public record ChecklistItem(String id, String text, boolean urgent) { }

    public record GearOption(String id, String name, String shortName, String description, String badge,
                             String securityRule, String prosCons, boolean recommended) { }

    public record GearAdvice(String recommendedId, String summary, List<GearOption> options) { }

    public record Metrics(int totalMinutes, int above8Minutes, int freezeMinutes, long airportMarginMin,
                          double minTempC, double maxTempC, boolean freezeRisk, boolean heatRisk,
                          boolean customsApplicable, boolean customsCompliant, boolean degradedMode) { }

    public record Advice(Status status, String diagnosis, List<RegulationSource> sources, List<Action> actions,
                         List<ChecklistItem> checklist, GearAdvice gear, Metrics metrics, String guide) { }

    public record Answer(Status status, String answer, List<RegulationSource> sources) { }
}
