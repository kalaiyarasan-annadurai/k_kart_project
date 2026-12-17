package com.kkart.product_service.repository;

import com.kkart.product_service.entity.ProductReview;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductReviewRepository extends JpaRepository<ProductReview, Long> {
    Page<ProductReview> findByProductIdOrderByCreatedAtDescIdDesc(Long productId, Pageable pageable);

    Optional<ProductReview> findByProductIdAndUserId(Long productId, Long userId);

    Optional<ProductReview> findByIdAndProductId(Long id, Long productId);

    List<ProductReview> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    @Query("select r.rating, count(r) from ProductReview r where r.productId = :productId group by r.rating")
    List<Object[]> countRatingsByProductId(@Param("productId") Long productId);

    @Query("select r.productId, count(r), avg(r.rating) from ProductReview r where r.productId in :productIds group by r.productId")
    List<Object[]> summarizeByProductIds(@Param("productIds") List<Long> productIds);
}
