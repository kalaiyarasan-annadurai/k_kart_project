package com.kkart.product_service.service;

import com.kkart.product_service.client.OrderClient;
import com.kkart.product_service.client.UserNotificationClient;
import com.kkart.product_service.dto.response.*;
import com.kkart.product_service.entity.Product;
import com.kkart.product_service.entity.ProductReview;
import com.kkart.product_service.entity.ProductReviewReply;
import com.kkart.product_service.exception.ProductNotFoundException;
import com.kkart.product_service.repository.ProductRepository;
import com.kkart.product_service.repository.ProductReviewReplyRepository;
import com.kkart.product_service.repository.ProductReviewRepository;
import com.kkart.product_service.request.ReviewReplyRequest;
import com.kkart.product_service.request.UpsertReviewRequest;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ProductReviewService {
    private final ProductRepository products;
    private final ProductReviewRepository reviews;
    private final ProductReviewReplyRepository replies;
    private final OrderClient orders;
    private final UserNotificationClient notifications;

    @Autowired
    public ProductReviewService(
            ProductRepository products,
            ProductReviewRepository reviews,
            ProductReviewReplyRepository replies,
            OrderClient orders,
            UserNotificationClient notifications) {
        this.products = products;
        this.reviews = reviews;
        this.replies = replies;
        this.orders = orders;
        this.notifications = notifications;
    }

    public ProductReviewService(
            ProductRepository products,
            ProductReviewRepository reviews,
            ProductReviewReplyRepository replies,
            OrderClient orders) {
        this(products, reviews, replies, orders, null);
    }

    public ProductReviewsPageResponse getProductReviews(Long productId, int page, int size) {
        requireActiveProduct(productId);
        Page<ProductReview> reviewPage = reviews.findByProductIdOrderByCreatedAtDescIdDesc(
                productId, PageRequest.of(page, size));
        Map<Integer, Long> ratingCounts = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            ratingCounts.put(star, 0L);
        }
        long totalCount = 0L;
        long weightedSum = 0L;
        for (Object[] row : reviews.countRatingsByProductId(productId)) {
            int star = ((Number) row[0]).intValue();
            long count = ((Number) row[1]).longValue();
            ratingCounts.put(star, count);
            totalCount += count;
            weightedSum += star * count;
        }
        Double average = totalCount == 0 ? null : Math.round((weightedSum * 10.0) / totalCount) / 10.0;
        Map<Long, List<ProductReviewReply>> repliesByReview = loadReplies(reviewPage.getContent());
        List<ProductReviewResponse> content = reviewPage.getContent().stream()
                .map(review -> toResponse(review, repliesByReview.getOrDefault(review.getId(), List.of())))
                .toList();
        return new ProductReviewsPageResponse(
                average,
                totalCount,
                ratingCounts,
                content,
                reviewPage.getNumber(),
                reviewPage.getSize(),
                reviewPage.getTotalElements(),
                reviewPage.getTotalPages());
    }

    public ReviewEligibilityResponse getEligibility(Long productId, Long userId) {
        requireActiveProduct(productId);
        boolean purchased = orders.hasPurchasedProduct(userId, productId);
        Optional<ProductReview> existing = reviews.findByProductIdAndUserId(productId, userId);
        ProductReviewResponse existingResponse = existing.map(review -> {
            List<ProductReviewReply> reviewReplies = replies.findByReviewIdInOrderByCreatedAtAscIdAsc(List.of(review.getId()));
            return toResponse(review, reviewReplies);
        }).orElse(null);
        return new ReviewEligibilityResponse(purchased, existing.isPresent(), existingResponse);
    }

    @Transactional
    public ProductReviewResponse upsertReview(Long productId, Long userId, String authorName, UpsertReviewRequest request) {
        requireActiveProduct(productId);
        if (!orders.hasPurchasedProduct(userId, productId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers who have ordered this product can leave a review.");
        }
        ProductReview review = reviews.findByProductIdAndUserId(productId, userId).orElseGet(() -> {
            ProductReview created = new ProductReview();
            created.setProductId(productId);
            created.setUserId(userId);
            return created;
        });
        review.setAuthorName(cleanAuthor(authorName));
        review.setRating(request.rating());
        String trimmedTitle = request.title() == null ? null : request.title().trim();
        review.setTitle(trimmedTitle == null || trimmedTitle.isEmpty() ? null : trimmedTitle);
        review.setComment(request.comment().trim());
        ProductReview saved = reviews.save(review);
        List<ProductReviewReply> reviewReplies = saved.getId() == null
                ? List.of()
                : replies.findByReviewIdInOrderByCreatedAtAscIdAsc(List.of(saved.getId()));
        return toResponse(saved, reviewReplies);
    }

    @Transactional
    public void deleteReview(Long productId, Long reviewId, Long userId, boolean isAdmin) {
        requireActiveProduct(productId);
        ProductReview review = reviews.findByIdAndProductId(reviewId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        if (!review.getUserId().equals(userId) && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot delete another user's review");
        }
        reviews.delete(review);
    }

    @Transactional
    public ReviewReplyResponse addReply(Long productId, Long reviewId, Long userId, String authorName, ReviewReplyRequest request) {
        requireActiveProduct(productId);
        ProductReview review = reviews.findByIdAndProductId(reviewId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
        ProductReviewReply reply = new ProductReviewReply();
        reply.setReview(review);
        reply.setUserId(userId);
        String cleanName = cleanAuthor(authorName);
        reply.setAuthorName(cleanName);
        reply.setComment(request.comment().trim());
        ReviewReplyResponse saved = toReplyResponse(replies.save(reply), review.getId());
        if (notifications != null && !review.getUserId().equals(userId)) {
            notifications.sendReviewReplyNotification(
                    review.getUserId(),
                    "New reply on your review",
                    cleanName + " replied to your product review.",
                    "/products/" + productId);
        }
        return saved;
    }

    @Transactional
    public void deleteReply(Long productId, Long reviewId, Long replyId, Long userId, boolean isAdmin) {
        requireActiveProduct(productId);
        ProductReviewReply reply = replies.findByIdAndReviewIdAndReviewProductId(replyId, reviewId, productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reply not found"));
        if (!reply.getUserId().equals(userId) && !isAdmin) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You cannot delete another user's reply");
        }
        replies.delete(reply);
    }

    public List<MyReviewResponse> myReviews(Long userId) {
        List<ProductReview> myList = reviews.findByUserIdOrderByCreatedAtDescIdDesc(userId);
        if (myList.isEmpty()) {
            return List.of();
        }
        List<Long> productIds = myList.stream().map(ProductReview::getProductId).distinct().toList();
        Map<Long, String> namesById = products.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Product::getName));
        return myList.stream()
                .map(r -> new MyReviewResponse(
                        r.getId(),
                        r.getProductId(),
                        namesById.getOrDefault(r.getProductId(), "Product #" + r.getProductId()),
                        r.getRating(),
                        r.getTitle(),
                        r.getComment(),
                        r.getCreatedAt(),
                        r.getUpdatedAt()))
                .toList();
    }

    private void requireActiveProduct(Long productId) {
        if (products.findByIdAndActiveTrue(productId).isEmpty()) {
            throw new ProductNotFoundException(productId);
        }
    }

    private Map<Long, List<ProductReviewReply>> loadReplies(List<ProductReview> reviewList) {
        List<Long> ids = reviewList.stream().map(ProductReview::getId).filter(Objects::nonNull).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        return replies.findByReviewIdInOrderByCreatedAtAscIdAsc(ids).stream()
                .collect(Collectors.groupingBy(reply -> reply.getReview().getId()));
    }

    private String cleanAuthor(String authorName) {
        if (authorName == null || authorName.isBlank()) {
            return "Customer";
        }
        String trimmed = authorName.trim();
        return trimmed.length() > 100 ? trimmed.substring(0, 100) : trimmed;
    }

    private ProductReviewResponse toResponse(ProductReview review, List<ProductReviewReply> reviewReplies) {
        List<ReviewReplyResponse> mappedReplies = reviewReplies.stream()
                .map(reply -> toReplyResponse(reply, review.getId()))
                .toList();
        return new ProductReviewResponse(
                review.getId(),
                review.getProductId(),
                review.getUserId(),
                review.getAuthorName(),
                review.getRating(),
                review.getTitle(),
                review.getComment(),
                true,
                review.getCreatedAt(),
                review.getUpdatedAt(),
                mappedReplies);
    }

    private ReviewReplyResponse toReplyResponse(ProductReviewReply reply, Long reviewId) {
        return new ReviewReplyResponse(
                reply.getId(),
                reviewId,
                reply.getUserId(),
                reply.getAuthorName(),
                reply.getComment(),
                reply.getCreatedAt(),
                reply.getUpdatedAt());
    }
}
