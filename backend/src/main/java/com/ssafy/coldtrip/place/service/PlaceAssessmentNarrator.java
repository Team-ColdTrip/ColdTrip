package com.ssafy.coldtrip.place.service;

import java.util.Optional;

public interface PlaceAssessmentNarrator {
    Optional<PlaceAssessmentNarration> narrate(PlaceAssessmentContext context);
}
