package com.kkart.user_service.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(String identifier, String email, @NotBlank String password) {
	public LoginRequest(String email, String password) {
		this(email, email, password);
	}

	public String resolvedIdentifier() {
		if (identifier != null && !identifier.isBlank()) {
			return identifier.trim();
		}
		if (email != null && !email.isBlank()) {
			return email.trim();
		}
		return "";
	}
}
