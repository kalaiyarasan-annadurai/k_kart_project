package com.kkart.product_service.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kkart.product_service.dto.ProductResponse;


@RestController
@RequestMapping("/api/products")
public class ProductController {

	@GetMapping("/{id}")
	public ResponseEntity<ProductResponse> order(@PathVariable Long id) {
		System.out.println("Product service has been called !! product id -> " + id);
		ProductResponse response = new ProductResponse(id, "iPhone 15", 79999.0, 10);
		return ResponseEntity.ok(response);
	}
}
