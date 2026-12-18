package com.ssafy.coldtrip.user.controller;

import com.ssafy.coldtrip.global.response.ApiResponse;
import com.ssafy.coldtrip.user.dto.ChangePasswordRequest;
import com.ssafy.coldtrip.user.dto.LoginRequest;
import com.ssafy.coldtrip.user.dto.ProfileResponse;
import com.ssafy.coldtrip.user.dto.SignupRequest;
import com.ssafy.coldtrip.user.dto.TokenResponse;
import com.ssafy.coldtrip.user.dto.UpdateProfileRequest;
import com.ssafy.coldtrip.user.security.JwtTokenService;
import com.ssafy.coldtrip.user.service.UserService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class UserController {

    private final UserService users;
    private final JwtTokenService tokens;

    public UserController(UserService users, JwtTokenService tokens) {
        this.users = users;
        this.tokens = tokens;
    }

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProfileResponse> signup(@RequestBody SignupRequest body) {
        return new ApiResponse<>(ProfileResponse.from(users.signup(body)));
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@RequestBody LoginRequest body) {
        return new ApiResponse<>(tokens.issue(users.login(body)));
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() {
        // The client discards the access token after this authenticated request.
    }

    @GetMapping("/me")
    public ApiResponse<ProfileResponse> profile(@AuthenticationPrincipal Jwt jwt) {
        return new ApiResponse<>(ProfileResponse.from(users.profile(JwtTokenService.memberId(jwt))));
    }

    @PatchMapping("/me")
    public ApiResponse<ProfileResponse> updateProfile(@AuthenticationPrincipal Jwt jwt,
            @RequestBody UpdateProfileRequest body) {
        return new ApiResponse<>(ProfileResponse.from(users.updateProfile(JwtTokenService.memberId(jwt), body)));
    }

    @PatchMapping("/me/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal Jwt jwt, @RequestBody ChangePasswordRequest body) {
        users.changePassword(JwtTokenService.memberId(jwt), body);
    }

    @DeleteMapping("/me")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void withdraw(@AuthenticationPrincipal Jwt jwt) {
        users.withdraw(JwtTokenService.memberId(jwt), jwt.getIssuedAt());
    }
}
