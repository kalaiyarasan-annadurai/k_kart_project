package com.kkart.order_service.repository;

import com.kkart.order_service.entity.Coupon;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CouponRepository extends JpaRepository<Coupon, Long> {
	Optional<Coupon> findByCodeIgnoreCase(String code);

	List<Coupon> findAllByOrderByIdDesc();

	@Query("select c from Coupon c where c.active = true and (c.expiresAt is null or c.expiresAt > :now) and (c.usageLimit is null or c.usedCount < c.usageLimit) order by c.id desc")
	List<Coupon> findActiveAvailable(@Param("now") LocalDateTime now);

	@Modifying
	@Query("update Coupon c set c.usedCount = c.usedCount + 1 where upper(c.code) = upper(:code) and c.active = true and (c.expiresAt is null or c.expiresAt > :now) and (c.usageLimit is null or c.usedCount < c.usageLimit)")
	int incrementUsageIfAvailable(@Param("code") String code, @Param("now") LocalDateTime now);

	@Modifying
	@Query("update Coupon c set c.usedCount = case when c.usedCount > 0 then c.usedCount - 1 else 0 end where upper(c.code) = upper(:code)")
	int decrementUsage(@Param("code") String code);
}
