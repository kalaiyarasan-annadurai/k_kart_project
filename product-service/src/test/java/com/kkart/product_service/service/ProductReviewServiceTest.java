package com.kkart.product_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.kkart.product_service.client.OrderClient;
import com.kkart.product_service.entity.Product;
import com.kkart.product_service.entity.ProductReview;
import com.kkart.product_service.entity.ProductReviewReply;
import com.kkart.product_service.repository.ProductRepository;
import com.kkart.product_service.repository.ProductReviewReplyRepository;
import com.kkart.product_service.repository.ProductReviewRepository;
import com.kkart.product_service.request.ReviewReplyRequest;
import com.kkart.product_service.request.UpsertReviewRequest;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class ProductReviewServiceTest {
    @Mock ProductRepository products;
    @Mock ProductReviewRepository reviews;
    @Mock ProductReviewReplyRepository replies;
    @Mock OrderClient orders;
    @InjectMocks ProductReviewService service;

    private Product activeProduct;

    @BeforeEach
    void setUp() {
        activeProduct = new Product();
        ReflectionTestUtils.setField(activeProduct, "id", 10L);
        activeProduct.setName("Phone X");
        activeProduct.setActive(true);
    }

    @Test
    void verifiedBuyerCanSubmitReview() {
        when(products.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(activeProduct));
        when(orders.hasPurchasedProduct(5L, 10L)).thenReturn(true);
        when(reviews.findByProductIdAndUserId(10L, 5L)).thenReturn(Optional.empty());
        when(reviews.save(any(ProductReview.class))).thenAnswer(inv -> {
            ProductReview saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 101L);
            return saved;
        });
        when(replies.findByReviewIdInOrderByCreatedAtAscIdAsc(List.of(101L))).thenReturn(List.of());

        var result = service.upsertReview(10L, 5L, "Kalai", new UpsertReviewRequest(5, " Great phone ", " Smooth performance "));
        assertEquals(101L, result.id());
        assertEquals(5, result.rating());
        assertEquals("Great phone", result.title());
        assertEquals("Smooth performance", result.comment());
        assertTrue(result.verifiedBuyer());
    }

    @Test
    void nonBuyerIsRejectedFromSubmittingReview() {
        when(products.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(activeProduct));
        when(orders.hasPurchasedProduct(7L, 10L)).thenReturn(false);

        ResponseStatusException error = assertThrows(
                ResponseStatusException.class,
                () -> service.upsertReview(10L, 7L, "Visitor", new UpsertReviewRequest(4, null, "Looks nice")));
        assertEquals(HttpStatus.FORBIDDEN, error.getStatusCode());
        verify(reviews, never()).save(any());
    }

    @Test
    void anySignedInUserCanReplyToAReviewWithoutPurchasing() {
        ProductReview existing = new ProductReview();
        ReflectionTestUtils.setField(existing, "id", 200L);
        existing.setProductId(10L);
        existing.setUserId(5L);

        when(products.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(activeProduct));
        when(reviews.findByIdAndProductId(200L, 10L)).thenReturn(Optional.of(existing));
        when(replies.save(any(ProductReviewReply.class))).thenAnswer(inv -> {
            ProductReviewReply saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 301L);
            return saved;
        });

        var reply = service.addReply(10L, 200L, 99L, "Another Shopper", new ReviewReplyRequest(" Thanks for sharing! "));
        assertEquals(301L, reply.id());
        assertEquals(200L, reply.reviewId());
        assertEquals("Thanks for sharing!", reply.comment());
        verifyNoInteractions(orders);
    }

    @Test
    void onlyOwnerOrAdminCanDeleteReviewAndReply() {
        ProductReview existing = new ProductReview();
        ReflectionTestUtils.setField(existing, "id", 200L);
        existing.setProductId(10L);
        existing.setUserId(5L);

        ProductReviewReply reply = new ProductReviewReply();
        ReflectionTestUtils.setField(reply, "id", 301L);
        reply.setReview(existing);
        reply.setUserId(6L);

        when(products.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(activeProduct));
        when(reviews.findByIdAndProductId(200L, 10L)).thenReturn(Optional.of(existing));
        when(replies.findByIdAndReviewIdAndReviewProductId(301L, 200L, 10L)).thenReturn(Optional.of(reply));

        ResponseStatusException reviewErr = assertThrows(
                ResponseStatusException.class,
                () -> service.deleteReview(10L, 200L, 88L, false));
        assertEquals(HttpStatus.FORBIDDEN, reviewErr.getStatusCode());

        ResponseStatusException replyErr = assertThrows(
                ResponseStatusException.class,
                () -> service.deleteReply(10L, 200L, 301L, 88L, false));
        assertEquals(HttpStatus.FORBIDDEN, replyErr.getStatusCode());

        service.deleteReply(10L, 200L, 301L, 88L, true);
        verify(replies).delete(reply);

        service.deleteReview(10L, 200L, 5L, false);
        verify(reviews).delete(existing);
    }

    @Test
    void listReviewsComputesAverageAndStarDistribution() {
        ProductReview r1 = new ProductReview();
        ReflectionTestUtils.setField(r1, "id", 1L);
        r1.setProductId(10L);
        r1.setUserId(5L);
        r1.setAuthorName("A");
        r1.setRating(5);
        r1.setComment("Awesome");

        when(products.findByIdAndActiveTrue(10L)).thenReturn(Optional.of(activeProduct));
        when(reviews.findByProductIdOrderByCreatedAtDescIdDesc(eq(10L), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(r1)));
        when(reviews.countRatingsByProductId(10L))
                .thenReturn(List.of(new Object[] { 5, 2L }, new Object[] { 4, 1L }));
        when(replies.findByReviewIdInOrderByCreatedAtAscIdAsc(List.of(1L))).thenReturn(List.of());

        var summary = service.getProductReviews(10L, 0, 10);
        assertEquals(4.7, summary.averageRating());
        assertEquals(3L, summary.reviewCount());
        assertEquals(2L, summary.ratingCounts().get(5));
        assertEquals(1L, summary.ratingCounts().get(4));
        assertEquals(0L, summary.ratingCounts().get(1));
    }
}
