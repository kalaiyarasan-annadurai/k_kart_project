package com.kkart.product_service.service;

import java.util.List;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.request.CreateProductRequest;

public interface ProductService {
	public ProductResponse getProduct(Long productId);
	public ProductResponse createProduct(CreateProductRequest request);
	public List<ProductResponse> getHomePageProduct();
}
