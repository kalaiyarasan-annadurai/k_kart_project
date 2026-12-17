package com.kkart.order_service.controller;

import com.kkart.order_service.dto.CreateOrderRequest;
import com.kkart.order_service.dto.OrderResponse;
import com.kkart.order_service.dto.UpdateOrderStatusRequest;
import com.kkart.order_service.enums.OrderStatus;
import com.kkart.order_service.service.OrderService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {
	private final OrderService service;

	public OrderController(OrderService service) {
		this.service = service;
	}

	@PostMapping
	public ResponseEntity<OrderResponse> create(@Valid @RequestBody CreateOrderRequest request,
			@AuthenticationPrincipal Jwt jwt) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.createOrder(userId(jwt), request));
	}

	@GetMapping("/mine")
	public List<OrderResponse> mine(@AuthenticationPrincipal Jwt jwt) {
		return service.mine(userId(jwt));
	}

	@PostMapping("/{orderId}/cancel")
	public OrderResponse cancel(@PathVariable Long orderId, @AuthenticationPrincipal Jwt jwt) {
		return service.cancelOrder(userId(jwt), orderId);
	}

	@GetMapping("/admin")
	public List<OrderResponse> adminOrders(@RequestParam(required = false) OrderStatus status) {
		return service.adminOrders(status);
	}

	@PatchMapping("/admin/{orderId}/status")
	public OrderResponse updateStatus(@PathVariable Long orderId,
			@Valid @RequestBody UpdateOrderStatusRequest request) {
		return service.updateStatus(orderId, request.status());
	}

	@GetMapping("/internal/purchases/check")
	public Map<String, Boolean> checkPurchase(@RequestParam Long userId, @RequestParam Long productId,
			@RequestHeader(value = "X-Service-Key", required = false) String serviceKey) {
		if (!service.isValidServiceKey(serviceKey))
			throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid service key");
		return Map.of("purchased", service.hasPurchasedProduct(userId, productId));
	}

	private Long userId(Jwt jwt) {
		Object id = jwt.getClaim("uid");
		if (!(id instanceof Number number))
			throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED,
					"Invalid account token");
		return number.longValue();
	}
}
