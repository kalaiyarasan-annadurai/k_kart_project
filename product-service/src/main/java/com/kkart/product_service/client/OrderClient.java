package com.kkart.product_service.client;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
public class OrderClient {
    private final RestClient client;
    private final String serviceApiKey;

    public OrderClient(
            RestClient.Builder builder,
            @Value("${app.order-service-url:http://localhost:8083}") String orderServiceUrl,
            @Value("${app.service-api-key}") String serviceApiKey) {
        if (serviceApiKey.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 UTF-8 bytes");
        }
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = builder.requestFactory(factory).baseUrl(orderServiceUrl).build();
        this.serviceApiKey = serviceApiKey;
    }

    public boolean hasPurchasedProduct(Long userId, Long productId) {
        try {
            Map<?, ?> response = client.get()
                    .uri(uri -> uri.path("/api/v1/orders/internal/purchases/check")
                            .queryParam("userId", userId)
                            .queryParam("productId", productId)
                            .build())
                    .header("X-Service-Key", serviceApiKey)
                    .retrieve()
                    .body(Map.class);
            return response != null && Boolean.TRUE.equals(response.get("purchased"));
        } catch (Exception ex) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Order verification is temporarily unavailable; please try again.");
        }
    }
}
