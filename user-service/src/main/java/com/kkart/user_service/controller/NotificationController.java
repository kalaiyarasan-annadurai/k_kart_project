package com.kkart.user_service.controller;

import com.kkart.user_service.service.NotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class NotificationController {
	private final NotificationService service;

	public NotificationController(NotificationService service) {
		this.service = service;
	}

	@GetMapping("/api/v1/users/me/notifications")
	public NotificationService.NotificationFeed mine(@AuthenticationPrincipal Jwt jwt) {
		return service.listForUser(userId(jwt));
	}

	@PatchMapping("/api/v1/users/me/notifications/{id}/read")
	public NotificationService.NotificationItem markRead(
			@PathVariable Long id,
			@AuthenticationPrincipal Jwt jwt) {
		return service.markRead(userId(jwt), id);
	}

	@PostMapping("/api/v1/users/me/notifications/read-all")
	public ResponseEntity<Void> markAllRead(@AuthenticationPrincipal Jwt jwt) {
		service.markAllRead(userId(jwt));
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/api/v1/users/internal/notifications")
	public ResponseEntity<NotificationService.NotificationItem> createInternal(
			@RequestHeader(value = "X-Service-Key", required = false) String serviceKey,
			@Valid @RequestBody CreateNotificationRequest request) {
		if (!service.isValidServiceKey(serviceKey)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid service key");
		}
		return ResponseEntity.status(HttpStatus.CREATED).body(service.createInternal(
				request.userId(),
				request.type(),
				request.title(),
				request.message(),
				request.link()));
	}

	private Long userId(Jwt jwt) {
		Object id = jwt.getClaim("uid");
		if (!(id instanceof Number number)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid account token");
		}
		return number.longValue();
	}

	public record CreateNotificationRequest(
			@NotNull @Positive Long userId,
			@NotBlank @Size(max = 30) String type,
			@NotBlank @Size(max = 120) String title,
			@NotBlank @Size(max = 500) String message,
			@Size(max = 255) String link) {
	}
}
