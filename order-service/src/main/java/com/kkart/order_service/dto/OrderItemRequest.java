package com.kkart.order_service.dto;

import jakarta.validation.constraints.*;

public record OrderItemRequest(@NotNull @Positive Long productId, @NotNull @Min(1) Integer quantity) {
}
