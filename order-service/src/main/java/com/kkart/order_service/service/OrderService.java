package com.kkart.order_service.service;

import com.kkart.order_service.client.ProductClient;
import com.kkart.order_service.client.UserNotificationClient;
import com.kkart.order_service.dto.*;
import com.kkart.order_service.entity.*;
import com.kkart.order_service.enums.OrderStatus;
import com.kkart.order_service.repository.OrderRepository;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional
public class OrderService {
	private static final Logger log = LoggerFactory.getLogger(OrderService.class);
	private final OrderRepository orders;
	private final ProductClient products;
	private final CouponService couponService;
	private final UserNotificationClient notifications;
	private final String serviceApiKey;

	@Autowired
	public OrderService(OrderRepository o, ProductClient p, CouponService couponService,
			UserNotificationClient notifications, @Value("${app.service-api-key}") String serviceApiKey) {
		orders = o;
		products = p;
		this.couponService = couponService;
		this.notifications = notifications;
		if (serviceApiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32)
			throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 UTF-8 bytes");
		this.serviceApiKey = serviceApiKey;
	}

	public OrderService(OrderRepository o, ProductClient p, CouponService couponService, String serviceApiKey) {
		this(o, p, couponService, null, serviceApiKey);
	}

	public OrderService(OrderRepository o, ProductClient p, String serviceApiKey) {
		this(o, p, null, null, serviceApiKey);
	}

	public OrderResponse createOrder(Long userId, CreateOrderRequest r) {
		BigDecimal subtotal = BigDecimal.ZERO;
		int totalItems = 0;
		List<OrderItem> entities = new ArrayList<>();
		List<OrderItemResponse> result = new ArrayList<>();
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		for (OrderItemRequest item : r.items()) {
			quantities.merge(item.productId(), item.quantity(), Integer::sum);
		}
		for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
			Long productId = entry.getKey();
			int quantity = entry.getValue();
			ProductResponse p = products.getProduct(productId);
			if (p == null || Boolean.FALSE.equals(p.active()))
				throw new IllegalArgumentException("Product is unavailable: " + productId);
			if (p.stockQuantity() == null || quantity > p.stockQuantity())
				throw new IllegalArgumentException("Not enough stock for " + p.name());
			BigDecimal line = p.price().multiply(BigDecimal.valueOf(quantity));
			OrderItem e = OrderItem.builder().productId(p.id()).productName(p.name()).quantity(quantity)
					.unitPrice(p.price()).totalPrice(line).build();
			entities.add(e);
			subtotal = subtotal.add(line);
			totalItems += quantity;
			result.add(new OrderItemResponse(p.id(), p.name(), quantity, p.price(), line));
		}
		boolean hasCoupon = r.couponCode() != null && !r.couponCode().isBlank();
		if (hasCoupon && couponService != null) {
			couponService.evaluate(r.couponCode(), subtotal);
		}
		products.reserveStock(serviceApiKey, quantities);
		CouponService.AppliedCoupon appliedCoupon = null;
		if (hasCoupon && couponService != null) {
			try {
				appliedCoupon = couponService.consumeForOrder(r.couponCode(), subtotal);
			} catch (RuntimeException couponEx) {
				try {
					products.releaseStock(serviceApiKey, quantities);
				} catch (RuntimeException releaseEx) {
					log.error("Failed to release reserved stock after coupon consumption failure for user {}", userId,
							releaseEx);
				}
				throw couponEx;
			}
		}
		BigDecimal discountAmount = appliedCoupon == null ? BigDecimal.ZERO : appliedCoupon.discountAmount();
		String couponCode = appliedCoupon == null ? null : appliedCoupon.code();
		BigDecimal total = subtotal.subtract(discountAmount).max(BigDecimal.ZERO);
		Order order = Order.builder()
				.orderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
				.userId(userId).status(OrderStatus.PLACED).currency("INR").shippingAddress(r.shippingAddress().trim())
				.subtotalAmount(subtotal).discountAmount(discountAmount).couponCode(couponCode)
				.totalAmount(total).totalItems(totalItems).build();
		entities.forEach(i -> i.setOrder(order));
		order.setItems(entities);
		try {
			Order saved = orders.save(order);
			notifyOrder(userId, "Order placed", "Order " + saved.getOrderNumber() + " has been placed.");
			return response(saved, result);
		} catch (RuntimeException ex) {
			if (couponCode != null && couponService != null) {
				try {
					couponService.releaseUsage(couponCode);
				} catch (RuntimeException couponReleaseEx) {
					log.error("Failed to release coupon usage after order persistence failure for user {}", userId,
							couponReleaseEx);
				}
			}
			try {
				products.releaseStock(serviceApiKey, quantities);
			} catch (RuntimeException releaseEx) {
				log.error("Failed to release reserved stock after order persistence failure for user {}", userId,
						releaseEx);
			}
			throw ex;
		}
	}

	@Transactional(readOnly = true)
	public List<OrderResponse> mine(Long userId) {
		return orders.findByUserIdOrderByCreatedAtDesc(userId).stream().map(this::toResponse).toList();
	}

	public OrderResponse cancelOrder(Long userId, Long orderId) {
		Order order = orders.findByIdAndUserId(orderId, userId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
		if (order.getStatus() != OrderStatus.CREATED && order.getStatus() != OrderStatus.PLACED) {
			throw new IllegalArgumentException("Only newly placed orders can be cancelled");
		}
		Map<Long, Integer> quantities = itemQuantities(order);
		if (!quantities.isEmpty()) {
			products.releaseStock(serviceApiKey, quantities);
		}
		if (order.getCouponCode() != null && couponService != null) {
			couponService.releaseUsage(order.getCouponCode());
		}
		order.setStatus(OrderStatus.CANCELLED);
		Order saved = orders.save(order);
		notifyOrder(userId, "Order cancelled", "Order " + saved.getOrderNumber() + " was cancelled.");
		return toResponse(saved);
	}

	@Transactional(readOnly = true)
	public List<OrderResponse> adminOrders(OrderStatus status) {
		List<Order> list = status == null
				? orders.findAllByOrderByCreatedAtDescIdDesc()
				: orders.findByStatusOrderByCreatedAtDescIdDesc(status);
		return list.stream().map(this::toResponse).toList();
	}

	public OrderResponse updateStatus(Long orderId, OrderStatus nextStatus) {
		Order order = orders.findById(orderId)
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
		OrderStatus current = order.getStatus();
		if (current == nextStatus) {
			throw new IllegalArgumentException("Order is already in status " + nextStatus);
		}
		if (!isAllowedTransition(current, nextStatus)) {
			throw new IllegalArgumentException("Cannot transition order from " + current + " to " + nextStatus);
		}
		if (nextStatus == OrderStatus.CANCELLED) {
			Map<Long, Integer> quantities = itemQuantities(order);
			if (!quantities.isEmpty()) {
				products.releaseStock(serviceApiKey, quantities);
			}
			if (order.getCouponCode() != null && couponService != null) {
				couponService.releaseUsage(order.getCouponCode());
			}
		}
		order.setStatus(nextStatus);
		Order saved = orders.save(order);
		notifyOrder(order.getUserId(), "Order " + nextStatus.name().toLowerCase(Locale.ROOT),
				"Order " + saved.getOrderNumber() + " is now " + nextStatus.name() + ".");
		return toResponse(saved);
	}

	private void notifyOrder(Long userId, String title, String message) {
		if (notifications != null) {
			notifications.sendOrderNotification(userId, title, message, "/orders");
		}
	}

	private boolean isAllowedTransition(OrderStatus current, OrderStatus next) {
		return switch (current) {
			case CREATED -> next == OrderStatus.PLACED || next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
			case PLACED -> next == OrderStatus.CONFIRMED || next == OrderStatus.SHIPPED
					|| next == OrderStatus.DELIVERED || next == OrderStatus.CANCELLED;
			case CONFIRMED -> next == OrderStatus.SHIPPED || next == OrderStatus.DELIVERED
					|| next == OrderStatus.CANCELLED;
			case SHIPPED -> next == OrderStatus.DELIVERED;
			case DELIVERED, CANCELLED -> false;
		};
	}

	private Map<Long, Integer> itemQuantities(Order order) {
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		for (OrderItem item : order.getItems()) {
			quantities.merge(item.getProductId(), item.getQuantity(), Integer::sum);
		}
		return quantities;
	}

	private OrderResponse toResponse(Order o) {
		List<OrderItemResponse> itemResponses = o.getItems().stream()
				.map(i -> new OrderItemResponse(i.getProductId(), i.getProductName(), i.getQuantity(),
						i.getUnitPrice(), i.getTotalPrice()))
				.toList();
		return response(o, itemResponses);
	}

	@Transactional(readOnly = true)
	public boolean hasPurchasedProduct(Long userId, Long productId) {
		return orders.existsByUserIdAndProductIdAndStatusNot(userId, productId, OrderStatus.CANCELLED);
	}

	public boolean isValidServiceKey(String suppliedKey) {
		byte[] expected = serviceApiKey.getBytes(StandardCharsets.UTF_8);
		byte[] supplied = suppliedKey == null ? new byte[0] : suppliedKey.getBytes(StandardCharsets.UTF_8);
		return MessageDigest.isEqual(expected, supplied);
	}

	private OrderResponse response(Order o, List<OrderItemResponse> i) {
		BigDecimal subtotal = o.getSubtotalAmount() == null ? o.getTotalAmount() : o.getSubtotalAmount();
		BigDecimal discount = o.getDiscountAmount() == null ? BigDecimal.ZERO : o.getDiscountAmount();
		return new OrderResponse(o.getId(), o.getOrderNumber(), o.getUserId(), o.getStatus().name(),
				subtotal, discount, o.getCouponCode(), o.getTotalAmount(),
				o.getTotalItems(), i, o.getCreatedAt(), o.getShippingAddress());
	}
}
