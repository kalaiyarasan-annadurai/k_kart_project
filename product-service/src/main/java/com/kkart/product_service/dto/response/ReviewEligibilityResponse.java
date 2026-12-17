package com.kkart.product_service.dto.response;

public record ReviewEligibilityResponse(
        boolean canReview,
        boolean hasReviewed,
        ProductReviewResponse existingReview) {
}
