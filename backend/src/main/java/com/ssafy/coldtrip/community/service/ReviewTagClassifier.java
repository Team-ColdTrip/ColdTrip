package com.ssafy.coldtrip.community.service;

import java.util.Optional;

import com.ssafy.coldtrip.community.dto.ReviewDto;

public interface ReviewTagClassifier {
    Optional<ReviewDto.Classification> classify(String content);
}
