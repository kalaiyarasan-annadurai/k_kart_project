package com.kkart.order_service.dto;

public record OrderItemRequest(
        Long productId,
        Integer quantity
) {
}