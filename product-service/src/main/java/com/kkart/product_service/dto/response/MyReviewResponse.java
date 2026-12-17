package com.kkart.product_service.dto.response;

import java.time.LocalDateTime;

public record MyReviewResponse(
        Long id,
        Long productId,
        String productName,
        Integer rating,
        String title,
        String comment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
