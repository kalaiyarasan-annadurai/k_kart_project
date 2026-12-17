package com.kkart.product_service.exception;

import com.kkart.product_service.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(ProductNotFoundException.class)
    public ResponseEntity<ErrorResponse> notFound(ProductNotFoundException ex, HttpServletRequest r) {
        return response(HttpStatus.NOT_FOUND, "PRODUCT_NOT_FOUND", ex.getMessage(), r);
    }

    @ExceptionHandler(ProductAlreadyExistsException.class)
    public ResponseEntity<ErrorResponse> duplicate(ProductAlreadyExistsException ex, HttpServletRequest r) {
        return response(HttpStatus.CONFLICT, "PRODUCT_ALREADY_EXISTS", ex.getMessage(), r);
    }

    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ErrorResponse> status(ResponseStatusException ex, HttpServletRequest r) {
        HttpStatus resolved = HttpStatus.resolve(ex.getStatusCode().value());
        String code = resolved == null ? "REQUEST_FAILED" : resolved.name();
        String message = ex.getReason() == null ? "Request failed" : ex.getReason();
        return ResponseEntity.status(ex.getStatusCode())
                .body(new ErrorResponse(code, message, Instant.now(), r.getRequestURI()));
    }

    @ExceptionHandler({ IllegalArgumentException.class, MethodArgumentNotValidException.class, ConstraintViolationException.class })
    public ResponseEntity<ErrorResponse> invalid(Exception ex, HttpServletRequest r) {
        String message = ex instanceof MethodArgumentNotValidException v
                ? v.getBindingResult().getFieldErrors().stream().findFirst()
                        .map(e -> e.getField() + " " + e.getDefaultMessage()).orElse("Invalid request")
                : ex.getMessage();
        return response(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message, r);
    }

    private ResponseEntity<ErrorResponse> response(HttpStatus s, String code, String message, HttpServletRequest r) {
        return ResponseEntity.status(s).body(new ErrorResponse(code, message, Instant.now(), r.getRequestURI()));
    }
}
