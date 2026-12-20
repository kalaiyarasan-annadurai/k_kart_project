package com.kkart.user_service.dto;

import java.time.Instant;

public record AccountResponse(
		Long id,
		String email,
		String fullName,
		String role,
		Instant createdAt,
		String phone,
		boolean phoneVerified,
		boolean hasPassword) {
}
