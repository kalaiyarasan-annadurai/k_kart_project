package com.kkart.product_service.client;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class UserNotificationClient {
    private static final Logger log = LoggerFactory.getLogger(UserNotificationClient.class);
    private final RestClient client;
    private final String serviceApiKey;

    public UserNotificationClient(
            RestClient.Builder builder,
            @Value("${app.user-service-url:http://localhost:8081}") String userServiceUrl,
            @Value("${app.service-api-key}") String serviceApiKey) {
        if (serviceApiKey.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 UTF-8 bytes");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(2));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.client = builder.requestFactory(factory).baseUrl(userServiceUrl).build();
        this.serviceApiKey = serviceApiKey;
    }

    public void sendReviewReplyNotification(Long userId, String title, String message, String link) {
        try {
            Map<String, Object> body = new HashMap<>();
            body.put("userId", userId);
            body.put("type", "REVIEW");
            body.put("title", title);
            body.put("message", message);
            if (link != null) {
                body.put("link", link);
            }
            client.post()
                    .uri("/api/v1/users/internal/notifications")
                    .header("X-Service-Key", serviceApiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .toBodilessEntity();
        } catch (Exception ex) {
            log.warn("Could not deliver review reply notification for user {}: {}", userId, ex.getMessage());
        }
    }
}
