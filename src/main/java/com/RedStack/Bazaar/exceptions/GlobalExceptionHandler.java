package com.RedStack.Bazaar.exceptions;

import com.RedStack.Bazaar.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import static com.RedStack.Bazaar.config.SecurityConfig.BASIC_CHALLENGE;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception, Object body, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        var servletRequest = ((ServletWebRequest) request).getRequest();
        String message;
        if (status.is5xxServerError()) {
            message = unexpectedMessage(exception);
        } else if (exception instanceof MethodArgumentNotValidException) {
            message = "Request validation failed.";
        } else if (exception instanceof HttpMessageNotReadableException) {
            message = "Request body is missing or malformed.";
        } else if (exception instanceof ResponseStatusException statusException
                && statusException.getReason() != null) {
            message = statusException.getReason();
        } else {
            message = "The request could not be processed.";
        }

        HttpHeaders responseHeaders = new HttpHeaders();
        responseHeaders.putAll(headers);
        responseHeaders.setContentType(MediaType.APPLICATION_JSON);
        if (status.value() == 401 && !responseHeaders.containsHeader(HttpHeaders.WWW_AUTHENTICATE)) {
            responseHeaders.set(HttpHeaders.WWW_AUTHENTICATE, BASIC_CHALLENGE);
        }
        return super.handleExceptionInternal(exception, ErrorResponse.of(status, message, servletRequest.getRequestURI()),
                responseHeaders, status, request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> forbidden(HttpServletRequest request) {
        return error(HttpStatus.FORBIDDEN, "Access denied.", request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<ErrorResponse> conflict(HttpServletRequest request) {
        return error(HttpStatus.CONFLICT, "Stock changed during this request. Try again.", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> unexpected(Exception exception, HttpServletRequest request) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, unexpectedMessage(exception), request);
    }

    private static String unexpectedMessage(Exception exception) {
        log.error("Unexpected API error ({})", exception.getClass().getSimpleName());
        return "An unexpected error occurred.";
    }

    private static ResponseEntity<ErrorResponse> error(
            HttpStatus status, String message, HttpServletRequest request) {
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON)
                .body(ErrorResponse.of(status, message, request.getRequestURI()));
    }
}
