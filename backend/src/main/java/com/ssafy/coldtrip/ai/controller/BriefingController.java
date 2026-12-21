package com.ssafy.coldtrip.ai.controller;

import com.ssafy.coldtrip.ai.dto.BriefingDto;
import com.ssafy.coldtrip.ai.service.RouteCoachService;
import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/plans/{planId}/ai-briefings")
public class BriefingController {
    private final RouteCoachService service;

    public BriefingController(RouteCoachService service) {
        this.service = service;
    }

    @PostMapping
    public ApiResponse<BriefingDto.Response> brief(@AuthenticationPrincipal Jwt jwt,
            @PathVariable long planId, @RequestBody BriefingDto.Request body) {
        long ownerId = JwtTokenService.memberId(jwt);
        return new ApiResponse<>(service.brief(ownerId, planId, body));
    }
}
