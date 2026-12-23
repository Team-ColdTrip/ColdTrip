package com.ssafy.coldtrip.ai.service;

import java.util.List;

public record ReportQuestionContext(ReportFacts facts, String question, List<RegulationSource> sources) { }
