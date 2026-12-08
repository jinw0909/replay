package com.replay.domain.user.service;

import com.replay.domain.user.dto.UserPasswordUpdateRequest;
import com.replay.domain.user.entity.User;
import com.replay.domain.user.repository.UserRepository;
import com.replay.global.exception.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class UserAccountService {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final PersistentTokenRepository persistentTokenRepository;

    @Transactional
    public void changePassword(
            String username,
            UserPasswordUpdateRequest request
    ) {

        User user = userRepository
                .findByUsernameForUpdate(username)
                .filter(User::isEnabled)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.UNAUTHORIZED,
                        "error.account.error.unauthorized"
                ));

        if (!passwordEncoder.matches(
                request.currentPassword(),
                user.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.current"
            );
        }

        String newPassword = request.newPassword();

        if (!newPassword.equals(request.confirmPassword())) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.mismatch"
            );
        }

        if (newPassword.length() < 8) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.length"
            );
        }

        if (newPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.tooLong"
            );
        }

        if (passwordEncoder.matches(
                newPassword,
                user.getPassword()
        )) {

            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.same"
            );
        }

        user.changePassword(
                passwordEncoder.encode(newPassword)
        );

        persistentTokenRepository.removeUserTokens(
                user.getUsername()
        );
    }
}