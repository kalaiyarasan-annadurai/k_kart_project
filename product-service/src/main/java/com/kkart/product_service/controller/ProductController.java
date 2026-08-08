package com.kkart.product_service.controller;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.request.CreateProductRequest;
import com.kkart.product_service.service.ProductService;

import jakarta.validation.constraints.Min;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
@Slf4j
@Validated
@CrossOrigin(origins = "http://localhost:5173")

public class ProductController {

    private final ProductService productService;
    
    @GetMapping("/test")
    public String test() {
    	return "HI.. test completed";
    }
    

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProduct(
            @PathVariable
            @Min(value = 1, message = "Product id must be greater than 0")
            Long id) {

        long startTime = System.currentTimeMillis();

        log.info(
                "Received product fetch request. productId={}",
                id
        );

        ProductResponse response = productService.getProduct(id);

        log.info(
                "Product fetch completed. productId={}, executionTimeMs={}",
                id,
                System.currentTimeMillis() - startTime
        );

        return ResponseEntity.ok(response);
    }
    @GetMapping("/get-home-page-products")
    public ResponseEntity<List<ProductResponse>> getHomePageProducts(){
    	
    	List<ProductResponse> response = 	productService.getHomePageProduct();
    	return ResponseEntity.ok(response);
    	
    }
    
    
    
    @PostMapping("/create-product")
    public ResponseEntity<ProductResponse> createProduct(
            @RequestBody CreateProductRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(productService.createProduct(request));
    }
}