package com.kkart.order_service.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;

public record CouponPreviewRequest(
		@NotBlank @Size(max = 40) String code,
		@NotNull @DecimalMin("0.01") BigDecimal subtotal) {
}
