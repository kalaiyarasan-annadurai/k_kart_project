package com.kkart.cart_service.client;
import com.kkart.cart_service.dto.ProductResponse; import org.springframework.cloud.openfeign.FeignClient; import org.springframework.web.bind.annotation.GetMapping; import org.springframework.web.bind.annotation.PathVariable;
@FeignClient(name="product-service",url="${app.product-service-url:}") public interface ProductClient { @GetMapping("/api/v1/products/{id}") ProductResponse getProduct(@PathVariable("id") Long id); }
