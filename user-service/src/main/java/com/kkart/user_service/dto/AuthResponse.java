package com.kkart.user_service.dto;

public record AuthResponse(String token, AccountResponse user) {
}
