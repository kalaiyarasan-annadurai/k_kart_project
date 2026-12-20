package com.kkart.user_service.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterOtpRequest(
		@NotBlank @Size(max = 30) String phone,
		@Email @Size(max = 320) String email) {
}
