package com.ssafy.coldtrip.user.service;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

import com.ssafy.coldtrip.user.domain.User;
import com.ssafy.coldtrip.user.dto.ChangePasswordRequest;
import com.ssafy.coldtrip.user.dto.LoginRequest;
import com.ssafy.coldtrip.user.dto.SignupRequest;
import com.ssafy.coldtrip.user.dto.UpdateProfileRequest;
import com.ssafy.coldtrip.user.mapper.UserMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UserService {

    private static final Pattern EMAIL = Pattern.compile(
            "[^\\s@]+@[\\p{L}\\p{N}](?:[\\p{L}\\p{N}-]*[\\p{L}\\p{N}])?"
            + "(?:\\.[\\p{L}\\p{N}](?:[\\p{L}\\p{N}-]*[\\p{L}\\p{N}])?)+",
            Pattern.UNICODE_CHARACTER_CLASS);
    private static final Pattern NAME_EDGES = Pattern.compile("^\\s+|(?<!\\s)\\s+$", Pattern.UNICODE_CHARACTER_CLASS);
    private static final int MAX_NICKNAME_LENGTH = 50;
    private static final Duration RECENT_AUTHENTICATION = Duration.ofMinutes(5);
    private static final int MAX_EMAIL_LENGTH = 254;

    private final UserMapper mapper;
    private final PasswordEncoder passwords;
    private final String dummyPasswordHash;

    public UserService(UserMapper mapper, PasswordEncoder passwords) {
        this.mapper = mapper;
        this.passwords = passwords;
        this.dummyPasswordHash = passwords.encode(UUID.randomUUID().toString());
    }

    public User signup(SignupRequest request) {
        validateNewPassword(request.password(), "password");
        User user = new User(validatedEmail(request.email()), validatedName(request.name()),
                passwords.encode(request.password()));
        try {
            mapper.insert(user);
            return user;
        } catch (DuplicateKeyException exception) {
            throw new UserInputException(HttpStatus.CONFLICT, "email", "이미 가입한 이메일입니다.");
        }
    }

    public User login(LoginRequest request) {
        if (!validPasswordInput(request.password())) {
            throw new UserInputException(HttpStatus.BAD_REQUEST, "password", "비밀번호를 입력해 주세요.");
        }
        User user = mapper.findByEmail(validatedEmail(request.email()));
        String hash = user == null ? dummyPasswordHash : user.getPasswordHash();
        if (!passwords.matches(request.password(), hash) || user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "이메일 또는 비밀번호를 확인해 주세요.");
        }
        return user;
    }

    public User socialLogin(String provider, String subject, String name) {
        User user = mapper.findBySocialIdentity(provider, subject);
        if (user != null) {
            return user;
        }

        User newUser = User.social(provider, subject, name);
        try {
            mapper.insert(newUser);
            return newUser;
        } catch (DuplicateKeyException exception) {
            User existing = mapper.findBySocialIdentity(provider, subject);
            if (existing != null) {
                return existing;
            }
            throw exception;
        }
    }

    public User profile(long id) {
        User user = mapper.findById(id);
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요.");
        }
        return user;
    }

    public User updateProfile(long id, UpdateProfileRequest request) {
        mapper.updateName(id, validatedName(request.name()));
        return profile(id);
    }

    public void changePassword(long id, ChangePasswordRequest request) {
        User user = profile(id);
        if (!"email".equals(user.getProvider())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "소셜 계정의 비밀번호는 해당 서비스에서 변경해 주세요.");
        }
        if (!validPasswordInput(request.currentPassword())
                || !passwords.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new UserInputException(HttpStatus.BAD_REQUEST, "currentPassword", "현재 비밀번호가 일치하지 않습니다.");
        }
        validateNewPassword(request.newPassword(), "newPassword");
        if (request.newPassword().equals(request.currentPassword())) {
            throw new UserInputException(HttpStatus.BAD_REQUEST, "newPassword", "현재와 다른 비밀번호를 입력해 주세요.");
        }
        if (mapper.changePassword(id, user.getAuthVersion(), passwords.encode(request.newPassword())) != 1) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요.");
        }
    }

    public void withdraw(long id, Instant authenticatedAt) {
        if (!authenticatedAt.plus(RECENT_AUTHENTICATION).isAfter(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "본인 확인이 만료되었습니다.");
        }
        if (mapper.deleteById(id) == 0) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "다시 로그인해 주세요.");
        }
    }

    private static boolean validPasswordInput(String password) {
        return password != null && !password.isBlank() && password.indexOf('\0') < 0
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    private static void validateNewPassword(String password, String field) {
        if (!validPasswordInput(password) || password.length() < 8) {
            throw new UserInputException(HttpStatus.BAD_REQUEST, field, "비밀번호는 8자 이상, UTF-8 기준 72바이트 이하여야 합니다.");
        }
    }

    private static String validatedEmail(String email) {
        String normalized = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > MAX_EMAIL_LENGTH || !EMAIL.matcher(normalized).matches()
                || normalized.chars().anyMatch(Character::isISOControl)) {
            throw new UserInputException(HttpStatus.BAD_REQUEST, "email", "올바른 이메일을 입력해 주세요.");
        }
        return normalized;
    }

    private static String validatedName(String name) {
        String normalized = name == null ? "" : NAME_EDGES.matcher(name).replaceAll("");
        if (normalized.isBlank() || normalized.length() > MAX_NICKNAME_LENGTH) {
            throw new UserInputException(HttpStatus.BAD_REQUEST, "name", "이름은 1자 이상, 50자 이하여야 합니다.");
        }
        return normalized;
    }
}
