package com.replay.global.exception;

import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Locale;

@RestControllerAdvice(basePackages = "com.replay.web.api")
@RequiredArgsConstructor
public class ApiExceptionHandler {

    private final MessageSource messageSource;

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(
            ApiException exception,
            Locale locale
    ) {

        String message = messageSource.getMessage(
                exception.getCode(),
                null,
                messageSource.getMessage(
                        "api.error.request",
                        null,
                        locale
                ),
                locale
        );

        return ResponseEntity
                .status(exception.getStatusCode())
                .body(new ApiError(
                        exception.getCode(),
                        message
                ));
    }


    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class
    })
    public ResponseEntity<ApiError> handleInvalidRequest(
            Locale locale
    ) {

        return handleApiException(
                new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "error.request.invalid"
                ),
                locale
        );
    }
    public record ApiError(
            String code,
            String message
    ) {}
}