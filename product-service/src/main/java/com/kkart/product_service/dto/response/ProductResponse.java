package com.kkart.product_service.dto.response;

import com.kkart.product_service.enums.ProductCategory;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Builder;

@Builder
public record ProductResponse(
        Long id,
        String name,
        BigDecimal price,
        Integer stockQuantity,
        String description,
        String brand,
        ProductCategory category,
        Boolean active,
        String imageUrl,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Double averageRating,
        Long reviewCount) implements Serializable {
    private static final long serialVersionUID = 1L;
}
