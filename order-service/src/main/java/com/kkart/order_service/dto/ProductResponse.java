package com.kkart.order_service.dto;

import java.math.BigDecimal;

public record ProductResponse(Long id, String name, BigDecimal price, Integer stockQuantity, Boolean active) {
}
