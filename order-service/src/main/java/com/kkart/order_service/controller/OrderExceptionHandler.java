package com.kkart.order_service.controller;

import feign.FeignException;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class OrderExceptionHandler {
	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<Map<String, String>> badRequest(IllegalArgumentException e) {
		return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
	}

	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<Map<String, String>> status(ResponseStatusException e) {
		return ResponseEntity.status(e.getStatusCode())
				.body(Map.of("message", e.getReason() == null ? "Request failed" : e.getReason()));
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<Map<String, String>> validation(MethodArgumentNotValidException e) {
		String message = e.getBindingResult().getFieldErrors().stream().findFirst()
				.map(error -> error.getField() + " " + error.getDefaultMessage()).orElse("Invalid order request");
		return ResponseEntity.badRequest().body(Map.of("message", message));
	}

	@ExceptionHandler(FeignException.BadRequest.class)
	public ResponseEntity<Map<String, String>> stockConflict(FeignException.BadRequest e) {
		return ResponseEntity.status(HttpStatus.CONFLICT)
				.body(Map.of("message", "Product stock changed or is unavailable; refresh your cart and retry."));
	}

	@ExceptionHandler(FeignException.NotFound.class)
	public ResponseEntity<Map<String, String>> productNotFound(FeignException.NotFound e) {
		return ResponseEntity.status(HttpStatus.NOT_FOUND)
				.body(Map.of("message", "A product in this order is no longer available."));
	}

	@ExceptionHandler(FeignException.class)
	public ResponseEntity<Map<String, String>> productService(FeignException e) {
		return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
				.body(Map.of("message", "Product service is unavailable; please retry."));
	}
}
