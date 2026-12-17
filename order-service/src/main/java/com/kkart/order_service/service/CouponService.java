package com.kkart.order_service.service;

import com.kkart.order_service.dto.CouponPreviewResponse;
import com.kkart.order_service.dto.CouponRequest;
import com.kkart.order_service.dto.CouponResponse;
import com.kkart.order_service.entity.Coupon;
import com.kkart.order_service.enums.DiscountType;
import com.kkart.order_service.repository.CouponRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class CouponService {
	private final CouponRepository coupons;

	public CouponService(CouponRepository coupons) {
		this.coupons = coupons;
	}

	@Transactional(readOnly = true)
	public List<CouponResponse> listActive() {
		return coupons.findActiveAvailable(LocalDateTime.now()).stream().map(this::toResponse).toList();
	}

	@Transactional(readOnly = true)
	public List<CouponResponse> listAll() {
		return coupons.findAllByOrderByIdDesc().stream().map(this::toResponse).toList();
	}

	public CouponResponse create(CouponRequest request) {
		String code = normalizeCode(request.code());
		if (coupons.findByCodeIgnoreCase(code).isPresent()) {
			throw new IllegalArgumentException("Coupon code already exists: " + code);
		}
		validateDiscountValues(request);
		Coupon coupon = new Coupon();
		apply(coupon, request, code);
		return toResponse(coupons.save(coupon));
	}

	public CouponResponse update(Long id, CouponRequest request) {
		Coupon coupon = coupons.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coupon not found"));
		String code = normalizeCode(request.code());
		coupons.findByCodeIgnoreCase(code)
				.filter(existing -> !existing.getId().equals(id))
				.ifPresent(existing -> {
					throw new IllegalArgumentException("Coupon code already exists: " + code);
				});
		validateDiscountValues(request);
		apply(coupon, request, code);
		return toResponse(coupons.save(coupon));
	}

	public void delete(Long id) {
		Coupon coupon = coupons.findById(id)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Coupon not found"));
		coupons.delete(coupon);
	}

	@Transactional(readOnly = true)
	public CouponPreviewResponse preview(String rawCode, BigDecimal subtotal) {
		AppliedCoupon applied = evaluate(rawCode, subtotal);
		BigDecimal finalTotal = subtotal.subtract(applied.discountAmount()).max(BigDecimal.ZERO);
		return new CouponPreviewResponse(
				true,
				applied.code(),
				applied.discountAmount(),
				finalTotal,
				"Coupon " + applied.code() + " applied");
	}

	@Transactional(readOnly = true)
	public AppliedCoupon evaluate(String rawCode, BigDecimal subtotal) {
		String code = normalizeCode(rawCode);
		Coupon coupon = coupons.findByCodeIgnoreCase(code)
				.orElseThrow(() -> new IllegalArgumentException("Invalid coupon code"));
		if (!coupon.isActive()) {
			throw new IllegalArgumentException("This coupon is no longer active");
		}
		if (coupon.getExpiresAt() != null && !coupon.getExpiresAt().isAfter(LocalDateTime.now())) {
			throw new IllegalArgumentException("This coupon has expired");
		}
		if (coupon.getUsageLimit() != null && coupon.getUsedCount() >= coupon.getUsageLimit()) {
			throw new IllegalArgumentException("This coupon has reached its usage limit");
		}
		BigDecimal minOrder = coupon.getMinOrderAmount() == null ? BigDecimal.ZERO : coupon.getMinOrderAmount();
		if (subtotal.compareTo(minOrder) < 0) {
			throw new IllegalArgumentException("Minimum order amount for " + coupon.getCode() + " is ₹" + minOrder);
		}
		BigDecimal discount;
		if (coupon.getDiscountType() == DiscountType.PERCENT) {
			discount = subtotal.multiply(coupon.getDiscountValue())
					.divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
			if (coupon.getMaxDiscountAmount() != null && discount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
				discount = coupon.getMaxDiscountAmount();
			}
		} else {
			discount = coupon.getDiscountValue();
		}
		if (discount.compareTo(subtotal) > 0) {
			discount = subtotal;
		}
		return new AppliedCoupon(coupon.getCode(), discount.setScale(2, RoundingMode.HALF_UP));
	}

	public AppliedCoupon consumeForOrder(String rawCode, BigDecimal subtotal) {
		AppliedCoupon evaluated = evaluate(rawCode, subtotal);
		int updated = coupons.incrementUsageIfAvailable(evaluated.code(), LocalDateTime.now());
		if (updated != 1) {
			throw new IllegalArgumentException("This coupon is no longer available");
		}
		return evaluated;
	}

	public void releaseUsage(String code) {
		if (code != null && !code.isBlank()) {
			coupons.decrementUsage(code.trim().toUpperCase(Locale.ROOT));
		}
	}

	private void validateDiscountValues(CouponRequest request) {
		if (request.discountType() == DiscountType.PERCENT
				&& request.discountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
			throw new IllegalArgumentException("Percentage discount cannot exceed 100");
		}
	}

	private void apply(Coupon coupon, CouponRequest request, String normalizedCode) {
		coupon.setCode(normalizedCode);
		coupon.setDescription(request.description().trim());
		coupon.setDiscountType(request.discountType());
		coupon.setDiscountValue(request.discountValue());
		coupon.setMinOrderAmount(request.minOrderAmount() == null ? BigDecimal.ZERO : request.minOrderAmount());
		coupon.setMaxDiscountAmount(request.maxDiscountAmount());
		coupon.setActive(request.active() == null || request.active());
		coupon.setExpiresAt(request.expiresAt());
		coupon.setUsageLimit(request.usageLimit());
	}

	private String normalizeCode(String code) {
		if (code == null || code.isBlank()) {
			throw new IllegalArgumentException("Enter a coupon code");
		}
		return code.trim().toUpperCase(Locale.ROOT);
	}

	private CouponResponse toResponse(Coupon coupon) {
		return new CouponResponse(
				coupon.getId(),
				coupon.getCode(),
				coupon.getDescription(),
				coupon.getDiscountType(),
				coupon.getDiscountValue(),
				coupon.getMinOrderAmount(),
				coupon.getMaxDiscountAmount(),
				coupon.isActive(),
				coupon.getExpiresAt(),
				coupon.getUsageLimit(),
				coupon.getUsedCount());
	}

	public record AppliedCoupon(String code, BigDecimal discountAmount) {
	}
}
