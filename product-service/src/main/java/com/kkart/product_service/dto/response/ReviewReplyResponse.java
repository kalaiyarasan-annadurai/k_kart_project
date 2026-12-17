package com.kkart.product_service.dto.response;

import java.time.LocalDateTime;

public record ReviewReplyResponse(
        Long id,
        Long reviewId,
        Long userId,
        String authorName,
        String comment,
        LocalDateTime createdAt,
        LocalDateTime updatedAt) {
}
