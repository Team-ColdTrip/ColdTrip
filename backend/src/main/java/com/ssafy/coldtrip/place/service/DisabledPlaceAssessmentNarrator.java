package com.ssafy.coldtrip.place.service;

import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!ai-live")
public class DisabledPlaceAssessmentNarrator implements PlaceAssessmentNarrator {
    @Override
    public Optional<PlaceAssessmentNarration> narrate(PlaceAssessmentContext context) {
        return Optional.empty();
    }
}
