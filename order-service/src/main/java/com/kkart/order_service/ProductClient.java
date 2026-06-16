package com.kkart.order_service;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

import com.kkart.order_service.dto.ProductResponse;

@FeignClient(name ="product-service")
public interface ProductClient {
	    @GetMapping("/api/products/{id}")
	    ProductResponse getProduct(@PathVariable("id") Long id);
}
