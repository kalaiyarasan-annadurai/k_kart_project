package com.kkart.product_service.dto.response;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.kkart.product_service.enums.ProductCategory;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import lombok.Builder;

@Builder
public record ProductResponse(

        @NotNull
        Long id,

        @NotBlank
        String name,

        @NotNull
        @PositiveOrZero
        BigDecimal price,

        @NotNull
        @PositiveOrZero
        Integer stockQuantity,
        String description,

        
        String brand,

        ProductCategory category,

        @NotNull
        Boolean active,
        
        LocalDateTime createdAt,

        LocalDateTime updatedAt

) implements Serializable {

    private static final long serialVersionUID = 1L;

    public ProductResponse {
        if (name != null) {
            name = name.trim();
        }
    }
}