package com.kkart.order_service.dto;

import com.kkart.order_service.enums.DiscountType;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponResponse(
		Long id,
		String code,
		String description,
		DiscountType discountType,
		BigDecimal discountValue,
		BigDecimal minOrderAmount,
		BigDecimal maxDiscountAmount,
		boolean active,
		LocalDateTime expiresAt,
		Integer usageLimit,
		int usedCount) {
}
