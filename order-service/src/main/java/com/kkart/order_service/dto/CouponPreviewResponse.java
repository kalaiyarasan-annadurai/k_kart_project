package com.kkart.order_service.dto;

import java.math.BigDecimal;

public record CouponPreviewResponse(
		boolean valid,
		String code,
		BigDecimal discountAmount,
		BigDecimal finalTotal,
		String message) {
}
