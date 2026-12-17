package com.kkart.order_service.dto;

import com.kkart.order_service.enums.DiscountType;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponRequest(
		@NotBlank @Size(max = 40) String code,
		@NotBlank @Size(max = 200) String description,
		@NotNull DiscountType discountType,
		@NotNull @DecimalMin("0.01") BigDecimal discountValue,
		@DecimalMin("0.00") BigDecimal minOrderAmount,
		@DecimalMin("0.01") BigDecimal maxDiscountAmount,
		Boolean active,
		LocalDateTime expiresAt,
		@Min(1) Integer usageLimit) {
}
