package com.kkart.order_service.entity;

import com.kkart.order_service.enums.DiscountType;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.*;

@Entity
@Table(name = "coupons", indexes = @Index(name = "idx_coupon_code", columnList = "code", unique = true))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Coupon {
	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, unique = true, length = 40)
	private String code;

	@Column(nullable = false, length = 200)
	private String description;

	@Enumerated(EnumType.STRING)
	@Column(name = "discount_type", nullable = false, length = 20)
	private DiscountType discountType;

	@Column(name = "discount_value", nullable = false, precision = 12, scale = 2)
	private BigDecimal discountValue;

	@Column(name = "min_order_amount", nullable = false, precision = 12, scale = 2)
	private BigDecimal minOrderAmount;

	@Column(name = "max_discount_amount", precision = 12, scale = 2)
	private BigDecimal maxDiscountAmount;

	@Builder.Default
	@Column(nullable = false)
	private boolean active = true;

	@Column(name = "expires_at")
	private LocalDateTime expiresAt;

	@Column(name = "usage_limit")
	private Integer usageLimit;

	@Builder.Default
	@Column(name = "used_count", nullable = false)
	private int usedCount = 0;

	@Column(name = "created_at", nullable = false, updatable = false)
	private LocalDateTime createdAt;

	@PrePersist
	public void prePersist() {
		if (createdAt == null) {
			createdAt = LocalDateTime.now();
		}
		if (minOrderAmount == null) {
			minOrderAmount = BigDecimal.ZERO;
		}
	}
}
