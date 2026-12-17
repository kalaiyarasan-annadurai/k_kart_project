package com.kkart.product_service.repository;

import com.kkart.product_service.entity.ProductReviewReply;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductReviewReplyRepository extends JpaRepository<ProductReviewReply, Long> {
    List<ProductReviewReply> findByReviewIdInOrderByCreatedAtAscIdAsc(List<Long> reviewIds);

    Optional<ProductReviewReply> findByIdAndReviewIdAndReviewProductId(Long id, Long reviewId, Long productId);
}
