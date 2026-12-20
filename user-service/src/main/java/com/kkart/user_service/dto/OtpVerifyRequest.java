package com.kkart.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record OtpVerifyRequest(
		@NotBlank @Size(max = 30) String phone,
		@NotBlank @Pattern(regexp = "^[0-9]{6}$", message = "must be a 6-digit code") String code) {
}
