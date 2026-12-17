package com.kkart.product_service.controller;

import com.kkart.product_service.dto.response.*;
import com.kkart.product_service.request.ReviewReplyRequest;
import com.kkart.product_service.request.UpsertReviewRequest;
import com.kkart.product_service.service.ProductReviewService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/products")
@Validated
public class ProductReviewController {
    private final ProductReviewService reviews;

    public ProductReviewController(ProductReviewService reviews) {
        this.reviews = reviews;
    }

    @GetMapping("/{id}/reviews")
    public ProductReviewsPageResponse list(
            @PathVariable @Min(1) Long id,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "10") @Min(1) int size) {
        if (size > 50) {
            throw new IllegalArgumentException("Page size cannot exceed 50");
        }
        return reviews.getProductReviews(id, page, size);
    }

    @GetMapping("/{id}/reviews/eligibility")
    public ReviewEligibilityResponse eligibility(
            @PathVariable @Min(1) Long id,
            @AuthenticationPrincipal Jwt jwt) {
        return reviews.getEligibility(id, userId(jwt));
    }

    @PostMapping("/{id}/reviews")
    public ProductReviewResponse upsert(
            @PathVariable @Min(1) Long id,
            @Valid @RequestBody UpsertReviewRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return reviews.upsertReview(id, userId(jwt), authorName(jwt), request);
    }

    @DeleteMapping("/{id}/reviews/{reviewId}")
    public ResponseEntity<Void> deleteReview(
            @PathVariable @Min(1) Long id,
            @PathVariable @Min(1) Long reviewId,
            @AuthenticationPrincipal Jwt jwt) {
        reviews.deleteReview(id, reviewId, userId(jwt), isAdmin(jwt));
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/reviews/{reviewId}/replies")
    public ResponseEntity<ReviewReplyResponse> addReply(
            @PathVariable @Min(1) Long id,
            @PathVariable @Min(1) Long reviewId,
            @Valid @RequestBody ReviewReplyRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reviews.addReply(id, reviewId, userId(jwt), authorName(jwt), request));
    }

    @DeleteMapping("/{id}/reviews/{reviewId}/replies/{replyId}")
    public ResponseEntity<Void> deleteReply(
            @PathVariable @Min(1) Long id,
            @PathVariable @Min(1) Long reviewId,
            @PathVariable @Min(1) Long replyId,
            @AuthenticationPrincipal Jwt jwt) {
        reviews.deleteReply(id, reviewId, replyId, userId(jwt), isAdmin(jwt));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/reviews/mine")
    public List<MyReviewResponse> mine(@AuthenticationPrincipal Jwt jwt) {
        return reviews.myReviews(userId(jwt));
    }

    private Long userId(Jwt jwt) {
        if (jwt == null || !(jwt.getClaim("uid") instanceof Number n)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid account token");
        }
        return n.longValue();
    }

    private String authorName(Jwt jwt) {
        String name = jwt.getClaimAsString("name");
        return name == null || name.isBlank() ? jwt.getSubject() : name;
    }

    private boolean isAdmin(Jwt jwt) {
        List<String> roles = jwt.getClaimAsStringList("roles");
        return roles != null && roles.contains("ADMIN");
    }
}
