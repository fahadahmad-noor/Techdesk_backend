package com.techdesk.auth.exception;

import com.techdesk.common.exception.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

// Extends common GlobalExceptionHandler, adds auth-specific handlers
@RestControllerAdvice
public class GlobalExceptionHandler extends com.techdesk.common.exception.GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(InvalidTokenException.class)
    public ResponseEntity<ErrorResponse> handleInvalidToken(InvalidTokenException ex) {
        log.warn("Invalid token: {}", ex.getMessage());
        return error(HttpStatus.UNAUTHORIZED, ex.getMessage());
    }

    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleUserNotFound(UserNotFoundException ex) {
        // Return 401 instead of 404 to avoid user enumeration attacks
        log.warn("User not found: {}", ex.getMessage());
        return error(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }

    @ExceptionHandler(TenantNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleTenantNotFound(TenantNotFoundException ex) {
        log.warn("Tenant not found: {}", ex.getMessage());
        return error(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(AccountDisabledException.class)
    public ResponseEntity<ErrorResponse> handleAccountDisabled(AccountDisabledException ex) {
        log.warn("Account disabled: {}", ex.getMessage());
        return error(HttpStatus.FORBIDDEN, ex.getMessage());
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ErrorResponse> handleBadCredentials(BadCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }

    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<ErrorResponse> handleAccountLocked(AccountLockedException ex) {
        log.warn("Login blocked — account locked, {}s remaining", ex.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.LOCKED)
                .header("Retry-After", String.valueOf(ex.getRetryAfterSeconds()))
                .body(ErrorResponse.of(HttpStatus.LOCKED.value(), HttpStatus.LOCKED.getReasonPhrase(),
                        ex.getMessage()));
    }

    // DaoAuthenticationProvider wraps any non-AuthenticationException thrown from
    // UserDetailsService.loadUserByUsername (e.g. our AccountDisabledException) into this —
    // unwrap so callers still get the correct status instead of a generic 500.
    @ExceptionHandler(InternalAuthenticationServiceException.class)
    public ResponseEntity<ErrorResponse> handleInternalAuthServiceException(InternalAuthenticationServiceException ex) {
        Throwable cause = ex.getCause();
        if (cause instanceof AccountDisabledException accountDisabled) {
            return handleAccountDisabled(accountDisabled);
        }
        log.error("Wrapped authentication failure", ex);
        return error(HttpStatus.UNAUTHORIZED, "Invalid credentials");
    }
}
