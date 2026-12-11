package com.replay.domain.user.service;

import com.replay.domain.user.dto.UserRegistrationRequest;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.entity.UserRole;
import com.replay.domain.user.repository.UserRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class UserRegistrationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public void register(UserRegistrationRequest request) {

        String username = request.username()
                .trim()
                .toLowerCase(Locale.ROOT);

        String password = request.password();

        String nickname = request.nickname().trim();

        if (!username.matches("[a-z0-9_]{4,30}")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.registration.username.invalid"
            );
        }

        if (password.length() < 8) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.length"
            );
        }

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.tooLong"
            );
        }

        if (!password.equals(request.confirmPassword())) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.mismatch"
            );
        }

        if (nickname.length() < 2 || nickname.length() > 20) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.registration.nickname.invalid"
            );
        }

        if (userRepository.existsByUsername(username)) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.username.duplicate"
            );
        }

        User user = new User(
                username,
                passwordEncoder.encode(password),
                nickname,
                UserRole.USER
        );

        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "error.registration.conflict"
            );
        }
    }
}