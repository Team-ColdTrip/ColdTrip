package com.ssafy.coldtrip.community.service;

import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("!ai-live")
public class DisabledReviewTagClassifier implements ReviewTagClassifier {
    @Override
    public Optional<com.ssafy.coldtrip.community.dto.ReviewDto.Classification> classify(String content) {
        return Optional.empty();
    }
}
