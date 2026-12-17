package com.kkart.order_service.service;

import com.kkart.order_service.client.ProductClient;
import com.kkart.order_service.dto.*;
import com.kkart.order_service.entity.*;
import com.kkart.order_service.enums.OrderStatus;
import com.kkart.order_service.repository.OrderRepository;
import java.math.BigDecimal;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class OrderService {
	private final OrderRepository orders;
	private final ProductClient products;
	private final String serviceApiKey;

	public OrderService(OrderRepository o, ProductClient p, @Value("${app.service-api-key}") String serviceApiKey) {
		orders = o;
		products = p;
		if (serviceApiKey.getBytes(java.nio.charset.StandardCharsets.UTF_8).length < 32)
			throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 UTF-8 bytes");
		this.serviceApiKey = serviceApiKey;
	}

	public OrderResponse createOrder(Long userId, CreateOrderRequest r) {
		BigDecimal total = BigDecimal.ZERO;
		int totalItems = 0;
		List<OrderItem> entities = new ArrayList<>();
		List<OrderItemResponse> result = new ArrayList<>();
		Map<Long, Integer> quantities = new LinkedHashMap<>();
		for (OrderItemRequest item : r.items()) {
			ProductResponse p = products.getProduct(item.productId());
			quantities.merge(item.productId(), item.quantity(), Integer::sum);
			if (p == null || Boolean.FALSE.equals(p.active()))
				throw new IllegalArgumentException("Product is unavailable: " + item.productId());
			if (p.stockQuantity() == null || item.quantity() > p.stockQuantity())
				throw new IllegalArgumentException("Not enough stock for " + p.name());
			BigDecimal line = p.price().multiply(BigDecimal.valueOf(item.quantity()));
			OrderItem e = OrderItem.builder().productId(p.id()).productName(p.name()).quantity(item.quantity())
					.unitPrice(p.price()).totalPrice(line).build();
			entities.add(e);
			total = total.add(line);
			totalItems += item.quantity();
			result.add(new OrderItemResponse(p.id(), p.name(), item.quantity(), p.price(), line));
		}
		products.reserveStock(serviceApiKey, quantities);
		Order order = Order.builder()
				.orderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT))
				.userId(userId).status(OrderStatus.PLACED).currency("INR").shippingAddress(r.shippingAddress().trim())
				.totalAmount(total).totalItems(totalItems).build();
		entities.forEach(i -> i.setOrder(order));
		order.setItems(entities);
		return response(orders.save(order), result);
	}

	@Transactional(readOnly = true)
	public List<OrderResponse> mine(Long userId) {
		return orders
				.findByUserIdOrderByCreatedAtDesc(userId).stream().map(
						o -> response(o,
								o.getItems().stream()
										.map(i -> new OrderItemResponse(i.getProductId(), i.getProductName(),
												i.getQuantity(), i.getUnitPrice(), i.getTotalPrice()))
										.toList()))
				.toList();
	}

	private OrderResponse response(Order o, List<OrderItemResponse> i) {
		return new OrderResponse(o.getId(), o.getOrderNumber(), o.getUserId(), o.getStatus().name(), o.getTotalAmount(),
				o.getTotalItems(), i, o.getCreatedAt(), o.getShippingAddress());
	}
}
