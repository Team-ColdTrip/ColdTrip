package com.ssafy.coldtrip.ai.service;

import java.util.List;

public record ReportNarrationContext(ReportFacts facts, List<RegulationSource> sources) { }
