package com.kkart.order_service.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record OrderResponse(
        Long id,
        String orderNumber,
        Long userId,
        String status,
        BigDecimal totalAmount,
        Integer totalItems,
        List<OrderItemResponse> items,
        LocalDateTime createdAt
) {
}