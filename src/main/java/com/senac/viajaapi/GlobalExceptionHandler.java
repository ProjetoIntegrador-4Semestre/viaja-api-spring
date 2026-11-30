package com.senac.viajaapi;

import org.springframework.http.HttpStatus;
import org.springframework.http.CacheControl;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AuthenticationRateLimitException.class)
    ResponseEntity<ProblemDetail> authenticationRateLimited(AuthenticationRateLimitException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "Wait before trying this access operation again.");
        problem.setTitle("Too many authentication attempts");
        problem.setProperty("retryAfter", ex.getRetryAfterSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .cacheControl(CacheControl.noStore())
                .header("Retry-After", Long.toString(ex.getRetryAfterSeconds()))
                .body(problem);
    }

    @ExceptionHandler(AuthenticationException.class)
    ProblemDetail unauthorized(AuthenticationException ex) {
        return problem(HttpStatus.UNAUTHORIZED,"Authentication failed","Invalid credentials");
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ProblemDetail forbidden(org.springframework.security.access.AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN,"Access denied","Access denied");
    }

    @ExceptionHandler(org.springframework.web.HttpRequestMethodNotSupportedException.class)
    org.springframework.http.ResponseEntity<ProblemDetail> methodNotAllowed(org.springframework.web.HttpRequestMethodNotSupportedException ex) {
        return org.springframework.http.ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .headers(ex.getHeaders()).body(problem(HttpStatus.METHOD_NOT_ALLOWED,"Method not allowed","Method not allowed"));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ProblemDetail badRequest(IllegalArgumentException ex) {
        return problem(HttpStatus.BAD_REQUEST,"Invalid request",ex.getMessage());
    }

    @ExceptionHandler(MapsConfigurationException.class)
    ProblemDetail mapsUnavailable(MapsConfigurationException ex) {
        return problem(HttpStatus.SERVICE_UNAVAILABLE,"Maps unavailable",ex.getMessage());
    }

    private ProblemDetail problem(HttpStatus status,String title,String detail){
        ProblemDetail problem=ProblemDetail.forStatusAndDetail(status,detail==null?status.getReasonPhrase():detail);
        problem.setTitle(title);
        return problem;
    }
}
