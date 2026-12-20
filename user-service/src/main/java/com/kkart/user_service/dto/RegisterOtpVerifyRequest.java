package com.kkart.user_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterOtpVerifyRequest(
		@NotBlank @Size(max = 30) String phone,
		@NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "must be a 6-digit code") String code,
		@NotBlank @Size(min = 2, max = 100) String fullName,
		@Email @Size(max = 320) String email,
		@Size(max = 72) String password) {
}
