package com.kkart.order_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.kkart.order_service.entity.Coupon;
import com.kkart.order_service.enums.DiscountType;
import com.kkart.order_service.repository.CouponRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CouponServiceTest {
	@Mock CouponRepository coupons;
	@InjectMocks CouponService service;

	@Test
	void percentCouponRespectsMaxDiscountCap() {
		Coupon c = Coupon.builder()
				.id(1L).code("SAVE20").description("20% off up to 500")
				.discountType(DiscountType.PERCENT).discountValue(new BigDecimal("20"))
				.minOrderAmount(new BigDecimal("1000")).maxDiscountAmount(new BigDecimal("500"))
				.active(true).build();
		when(coupons.findByCodeIgnoreCase("SAVE20")).thenReturn(Optional.of(c));

		var preview = service.preview(" save20 ", new BigDecimal("5000.00"));
		assertTrue(preview.valid());
		assertEquals("SAVE20", preview.code());
		assertEquals(new BigDecimal("500.00"), preview.discountAmount());
		assertEquals(new BigDecimal("4500.00"), preview.finalTotal());
	}

	@Test
	void rejectsExpiredOrBelowMinimumCoupons() {
		Coupon expired = Coupon.builder()
				.id(2L).code("OLD10").discountType(DiscountType.FLAT).discountValue(new BigDecimal("100"))
				.minOrderAmount(BigDecimal.ZERO).active(true).expiresAt(LocalDateTime.now().minusDays(1)).build();
		when(coupons.findByCodeIgnoreCase("OLD10")).thenReturn(Optional.of(expired));
		assertThrows(IllegalArgumentException.class, () -> service.evaluate("OLD10", new BigDecimal("500")));

		Coupon minOrder = Coupon.builder()
				.id(3L).code("BIG500").discountType(DiscountType.FLAT).discountValue(new BigDecimal("500"))
				.minOrderAmount(new BigDecimal("2000")).active(true).build();
		when(coupons.findByCodeIgnoreCase("BIG500")).thenReturn(Optional.of(minOrder));
		assertThrows(IllegalArgumentException.class, () -> service.evaluate("BIG500", new BigDecimal("1500")));
	}

	@Test
	void consumeForOrderIncrementsUsageAtomically() {
		Coupon flat = Coupon.builder()
				.id(4L).code("FLAT150").discountType(DiscountType.FLAT).discountValue(new BigDecimal("150"))
				.minOrderAmount(BigDecimal.ZERO).active(true).usageLimit(10).usedCount(2).build();
		when(coupons.findByCodeIgnoreCase("FLAT150")).thenReturn(Optional.of(flat));
		when(coupons.incrementUsageIfAvailable(eq("FLAT150"), any(LocalDateTime.class))).thenReturn(1);

		var applied = service.consumeForOrder("flat150", new BigDecimal("1000"));
		assertEquals("FLAT150", applied.code());
		assertEquals(new BigDecimal("150.00"), applied.discountAmount());
	}
}
