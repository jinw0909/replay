package com.replay.domain.player.service;

import com.replay.global.exception.ApiException;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    private PasswordPolicy() {
    }

    public static void validate(
            String password,
            String confirmPassword
    ) {

        if (!password.equals(confirmPassword)) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "error.account.password.error.mismatch"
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
    }
}
