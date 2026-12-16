package com.kkart.user_service.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;

public final class JwtTokens {
	private static final ObjectMapper JSON = new ObjectMapper();

	private JwtTokens() {
	}

	public static String issue(Long userId, String subject, String name, String role) {
		try {
			long now = Instant.now().getEpochSecond();
			Map<String, Object> h = Map.of("alg", "HS256", "typ", "JWT");
			Map<String, Object> c = Map.of("uid", userId, "sub", subject, "name", name, "roles", List.of(role), "iat",
					now, "exp", now + 28800, "iss", "kkart-user-service");
			String a = enc(JSON.writeValueAsBytes(h)), b = enc(JSON.writeValueAsBytes(c)), input = a + "." + b;
			Mac m = Mac.getInstance("HmacSHA256");
			m.init(new SecretKeySpec(secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return input + "." + enc(m.doFinal(input.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception e) {
			throw new IllegalStateException("Could not create access token", e);
		}
	}

	public static Map<String, Object> verify(String token) {
		try {
			String[] p = token.split("\\.");
			if (p.length != 3)
				return null;
			String input = p[0] + "." + p[1];
			Mac m = Mac.getInstance("HmacSHA256");
			m.init(new SecretKeySpec(secret().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			if (!java.security.MessageDigest.isEqual(m.doFinal(input.getBytes(StandardCharsets.UTF_8)),
					Base64.getUrlDecoder().decode(p[2])))
				return null;
			Map<?, ?> h = JSON.readValue(Base64.getUrlDecoder().decode(p[0]), Map.class);
			if (!"HS256".equals(h.get("alg")))
				return null;
			Map<String, Object> c = JSON.readValue(Base64.getUrlDecoder().decode(p[1]),
					new com.fasterxml.jackson.core.type.TypeReference<>() {
					});
			if (((Number) c.getOrDefault("exp", 0)).longValue() <= Instant.now().getEpochSecond())
				return null;
			return c;
		} catch (Exception e) {
			return null;
		}
	}

	private static String enc(byte[] b) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
	}

	private static String secret() {
		return System.getenv().getOrDefault("APP_JWT_SECRET", "local-only-kkart-jwt-secret-change-before-deploy-2026");
	}
}
