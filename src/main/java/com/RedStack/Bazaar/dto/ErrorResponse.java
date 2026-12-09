package com.RedStack.Bazaar.dto;

import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;

import java.time.Instant;

public record ErrorResponse(Instant timestamp, int status, String error, String message, String path) {

    public static ErrorResponse of(HttpStatusCode status, String message, String path) {
        HttpStatus knownStatus = HttpStatus.resolve(status.value());
        String error = knownStatus == null ? "HTTP error" : knownStatus.getReasonPhrase();
        return new ErrorResponse(Instant.now(), status.value(), error, message, path);
    }
}
