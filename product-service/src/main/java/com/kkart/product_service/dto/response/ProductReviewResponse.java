package com.kkart.product_service.dto.response;

import java.time.LocalDateTime;
import java.util.List;

public record ProductReviewResponse(
        Long id,
        Long productId,
        Long userId,
        String authorName,
        Integer rating,
        String title,
        String comment,
        boolean verifiedBuyer,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<ReviewReplyResponse> replies) {
}
