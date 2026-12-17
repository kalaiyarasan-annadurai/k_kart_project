package com.kkart.product_service.dto.response;

import java.util.List;
import java.util.Map;

public record ProductReviewsPageResponse(
        Double averageRating,
        long reviewCount,
        Map<Integer, Long> ratingCounts,
        List<ProductReviewResponse> content,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
