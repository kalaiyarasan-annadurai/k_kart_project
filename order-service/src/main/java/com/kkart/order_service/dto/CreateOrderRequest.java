package com.kkart.order_service.dto;

import java.util.List;

public record CreateOrderRequest(
        Long userId,
        List<OrderItemRequest> items
) {
}