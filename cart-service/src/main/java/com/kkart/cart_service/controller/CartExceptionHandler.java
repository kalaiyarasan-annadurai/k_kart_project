package com.kkart.cart_service.controller;

import feign.FeignException;
import jakarta.validation.ConstraintViolationException;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class CartExceptionHandler {
	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
		return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException e) {
		String message = e.getBindingResult().getFieldErrors().stream().findFirst()
				.map(error -> error.getField() + " " + error.getDefaultMessage()).orElse("Invalid cart request");
		return ResponseEntity.badRequest().body(Map.of("message", message));
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<Map<String, String>> constraint(ConstraintViolationException e) {
		return ResponseEntity.badRequest().body(Map.of("message", "Invalid cart request"));
	}

	@ExceptionHandler(FeignException.NotFound.class)
	public ResponseEntity<Map<String, String>> productNotFound(FeignException.NotFound e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Product not found"));
	}

	@ExceptionHandler(FeignException.class)
	public ResponseEntity<Map<String, String>> productService(FeignException e) {
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(Map.of("message", "Product service is unavailable; please retry."));
	}
}
