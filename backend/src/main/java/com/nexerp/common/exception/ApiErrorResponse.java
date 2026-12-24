package com.nexerp.common.exception;

import java.time.OffsetDateTime;
import java.util.Map;

public record ApiErrorResponse(
    OffsetDateTime timestamp,
    int status,
    String error,
    String message,
    String path,
    Map<String, String> validationErrors
) {
    public static ApiErrorResponse of(
        int status,
        String error,
        String message,
        String path
    ) {
        return new ApiErrorResponse(
            OffsetDateTime.now(),
            status,
            error,
            message,
            path,
            null
        );
    }

    public static ApiErrorResponse validation(
        int status,
        String error,
        String message,
        String path,
        Map<String, String> validationErrors
    ) {
        return new ApiErrorResponse(
            OffsetDateTime.now(),
            status,
            error,
            message,
            path,
            validationErrors
        );
    }
}
