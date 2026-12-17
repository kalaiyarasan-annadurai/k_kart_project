package com.kkart.order_service.client;

import com.kkart.order_service.dto.ProductResponse;
import java.util.Map;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

@FeignClient(name = "product-service", url = "${app.product-service-url:}")
public interface ProductClient {
	@GetMapping("/api/v1/products/{id}")
	ProductResponse getProduct(@PathVariable("id") Long id);

	@PostMapping("/api/v1/products/internal/reservations")
	void reserveStock(@RequestHeader("X-Service-Key") String serviceKey, @RequestBody Map<Long, Integer> items);

	@PostMapping("/api/v1/products/internal/reservations/release")
	void releaseStock(@RequestHeader("X-Service-Key") String serviceKey, @RequestBody Map<Long, Integer> items);
}
