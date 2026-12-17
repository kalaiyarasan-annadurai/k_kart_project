package com.kkart.order_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.kkart.order_service.entity.Order;
import com.kkart.order_service.enums.OrderStatus;

public interface OrderRepository extends JpaRepository<Order, Long> {

	Optional<Order> findByOrderNumber(String orderNumber);

	Optional<Order> findByIdAndUserId(Long id, Long userId);

	List<Order> findByUserIdOrderByCreatedAtDesc(Long userId);

	List<Order> findAllByOrderByCreatedAtDescIdDesc();

	List<Order> findByStatusOrderByCreatedAtDescIdDesc(OrderStatus status);

	@Query("select (count(o) > 0) from Order o join o.items i where o.userId = :userId and i.productId = :productId and o.status <> :excludedStatus")
	boolean existsByUserIdAndProductIdAndStatusNot(@Param("userId") Long userId, @Param("productId") Long productId,
			@Param("excludedStatus") OrderStatus excludedStatus);
}