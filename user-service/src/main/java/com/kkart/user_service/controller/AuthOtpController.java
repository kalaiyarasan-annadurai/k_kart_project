package com.kkart.user_service.controller;

import com.kkart.user_service.dto.AccountResponse;
import com.kkart.user_service.dto.AuthResponse;
import com.kkart.user_service.dto.OtpRequest;
import com.kkart.user_service.dto.OtpRequestResponse;
import com.kkart.user_service.dto.OtpVerifyRequest;
import com.kkart.user_service.dto.RegisterOtpRequest;
import com.kkart.user_service.dto.RegisterOtpVerifyRequest;
import com.kkart.user_service.service.OtpService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class AuthOtpController {
	private final OtpService otpService;

	public AuthOtpController(OtpService otpService) {
		this.otpService = otpService;
	}

	@PostMapping({ "/api/v1/auth/otp/request", "/api/users/auth/otp/request" })
	public OtpRequestResponse requestLoginOtp(@Valid @RequestBody OtpRequest request) {
		return otpService.requestLoginOtp(request.phone());
	}

	@PostMapping({ "/api/v1/auth/otp/verify", "/api/users/auth/otp/verify" })
	public AuthResponse verifyLoginOtp(@Valid @RequestBody OtpVerifyRequest request) {
		return otpService.verifyLoginOtp(request.phone(), request.code());
	}

	@PostMapping({ "/api/v1/auth/register/otp/request", "/api/users/auth/register/otp/request" })
	public OtpRequestResponse requestRegisterOtp(@Valid @RequestBody RegisterOtpRequest request) {
		return otpService.requestRegisterOtp(request.phone(), request.email());
	}

	@PostMapping({ "/api/v1/auth/register/otp/verify", "/api/users/auth/register/otp/verify" })
	public ResponseEntity<AuthResponse> verifyRegisterOtp(@Valid @RequestBody RegisterOtpVerifyRequest request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(otpService.verifyRegisterOtp(
				request.phone(), request.code(), request.fullName(), request.email(), request.password()));
	}

	@PostMapping("/api/v1/users/me/phone/otp/request")
	public OtpRequestResponse requestPhoneVerifyOtp(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody OtpRequest request) {
		return otpService.requestPhoneVerifyOtp(userId(jwt), request.phone());
	}

	@PostMapping("/api/v1/users/me/phone/otp/verify")
	public AccountResponse verifyPhoneOtp(@AuthenticationPrincipal Jwt jwt,
			@Valid @RequestBody OtpVerifyRequest request) {
		return otpService.verifyPhoneOtp(userId(jwt), request.phone(), request.code());
	}

	private Long userId(Jwt jwt) {
		Object id = jwt.getClaim("uid");
		if (!(id instanceof Number n)) {
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid account token");
		}
		return n.longValue();
	}
}
