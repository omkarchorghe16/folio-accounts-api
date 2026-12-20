package com.foliopro.accounts.common.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.ErrorResponse;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Shapes every error as an RFC 9457 problem (see {@link Problems}). A message never says which part of a sign in was wrong, and nothing the user
 * sent (passwords, emails) is logged: only field names are.
 */
@RestControllerAdvice
public class ApiExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(DuplicateEmailException.class)
    ResponseEntity<ProblemDetail> duplicateEmail(DuplicateEmailException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.CONFLICT, "duplicate email", request);
        return response(HttpStatus.CONFLICT, exception.getMessage(), Map.of("email", exception.getMessage()));
    }

    @ExceptionHandler(DuplicateUsernameException.class)
    ResponseEntity<ProblemDetail> duplicateUsername(DuplicateUsernameException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.CONFLICT, "duplicate username", request);
        return response(HttpStatus.CONFLICT, exception.getMessage(), Map.of("username", exception.getMessage()));
    }

    @ExceptionHandler({InvalidCredentialsException.class, InvalidTokenException.class})
    ResponseEntity<ProblemDetail> unauthorized(RuntimeException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.UNAUTHORIZED, "unauthorized", request);
        return response(HttpStatus.UNAUTHORIZED, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(ForbiddenException.class)
    ResponseEntity<ProblemDetail> forbidden(ForbiddenException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.FORBIDDEN, "forbidden", request);
        return response(HttpStatus.FORBIDDEN, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(ResourceNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(ResourceNotFoundException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.NOT_FOUND, "not found", request);
        return response(HttpStatus.NOT_FOUND, exception.getMessage(), Map.of());
    }

    @ExceptionHandler(TooManyAttemptsException.class)
    ResponseEntity<ProblemDetail> tooManyAttempts(TooManyAttemptsException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.TOO_MANY_REQUESTS, "too many sign in attempts", request);
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()))
                .body(Problems.of(HttpStatus.TOO_MANY_REQUESTS, exception.getMessage(), Map.of()));
    }

    @ExceptionHandler(InvalidRegistrationException.class)
    ResponseEntity<ProblemDetail> invalidRegistration(InvalidRegistrationException exception, HttpServletRequest request) {
        logValidationFailure(exception.getDetails(), request);
        return response(HttpStatus.BAD_REQUEST, exception.getMessage(), exception.getDetails());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> validation(MethodArgumentNotValidException exception, HttpServletRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(fieldError -> details.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage()));
        logValidationFailure(details, request);
        return response(HttpStatus.BAD_REQUEST, "Request validation failed", details);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<ProblemDetail> constraintViolation(ConstraintViolationException exception, HttpServletRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        exception.getConstraintViolations()
                .forEach(violation -> details.put(violation.getPropertyPath().toString(), violation.getMessage()));
        logValidationFailure(details, request);
        return response(HttpStatus.BAD_REQUEST, "Request validation failed", details);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HttpMessageNotReadableException.class})
    ResponseEntity<ProblemDetail> malformed(Exception exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.BAD_REQUEST, "malformed request", request);
        return response(HttpStatus.BAD_REQUEST, "Invalid request parameter or JSON body", Map.of());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<ProblemDetail> unknownPath(NoResourceFoundException exception, HttpServletRequest request) {
        logClientFailure(HttpStatus.NOT_FOUND, "unknown path", request);
        return response(HttpStatus.NOT_FOUND, "No such endpoint", Map.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<ProblemDetail> wrongMethod(HttpRequestMethodNotSupportedException exception,
            HttpServletRequest request) {
        logClientFailure(HttpStatus.METHOD_NOT_ALLOWED, "method not allowed", request);
        return response(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed for this endpoint", Map.of());
    }

    /**
     * Spring's own request errors (an unsupported media type, a missing parameter, ...) keep the status and headers they
     * carry; anything else is a server error whose cause is only logged.
     */
    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> unexpected(Exception exception, HttpServletRequest request) {
        if (exception instanceof ErrorResponse framework) {
            logClientFailure(HttpStatus.valueOf(framework.getStatusCode().value()), "request rejected", request);
            return ResponseEntity.status(framework.getStatusCode()).headers(framework.getHeaders())
                    .body(Problems.of(framework.getStatusCode(), framework.getBody().getDetail(), Map.of()));
        }
        log.error("Unhandled API exception: method={} path={}", request.getMethod(),
                sanitize(request.getRequestURI()), exception);
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected server error", Map.of());
    }

    private void logClientFailure(HttpStatus status, String category, HttpServletRequest request) {
        log.warn("API request failed: status={} category={} method={} path={}", status.value(), category,
                request.getMethod(), sanitize(request.getRequestURI()));
    }

    private void logValidationFailure(Map<String, String> details, HttpServletRequest request) {
        // Field names only: the messages and rejected values can repeat what the user sent.
        log.warn("API request failed: status=400 category=validation method={} path={} fields={}",
                request.getMethod(), sanitize(request.getRequestURI()), sanitize(String.join(",", details.keySet())));
    }

    private String sanitize(String value) {
        return value.replaceAll("[\\r\\n\\p{Cntrl}]", "?");
    }

    private ResponseEntity<ProblemDetail> response(HttpStatus status, String message, Map<String, String> details) {
        return ResponseEntity.status(status).body(Problems.of(status, message, details));
    }
}
