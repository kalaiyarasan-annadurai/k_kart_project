package com.kkart.user_service.dto;

public record OtpRequestResponse(String message, int retryAfterSeconds, int expiresInSeconds, String deliveryChannel) {
}
