package com.kkart.order_service.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import com.kkart.order_service.dto.ProductResponse;

@FeignClient(name ="product-service")
public interface ProductClient {
	    @GetMapping("/api/v1/products/{id}")
	    ProductResponse getProduct(@PathVariable("id") Long id);
}
