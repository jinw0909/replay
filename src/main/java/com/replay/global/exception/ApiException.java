package com.replay.global.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public class ApiException extends ResponseStatusException {

    private final String code;

    public ApiException(HttpStatus status, String code) {
        this(status, code, null);
    }

    public ApiException(
            HttpStatus status,
            String code,
            Throwable cause
    ) {
        super(status, code, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}