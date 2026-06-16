package com.kkart.order_service.service;

import org.springframework.stereotype.Service;

import com.kkart.order_service.ProductClient;
import com.kkart.order_service.dto.ProductResponse;

import lombok.RequiredArgsConstructor;

@Service
public class OrderService {
	private  final ProductClient productClient;
	public OrderService(ProductClient productClient) { this.productClient = productClient; }

    public String placeOrder(Long productId) {

        ProductResponse product =
                productClient.getProduct(productId);

        return "Order placed for product: " + product.name() + " Price: " + product.price();
}
}
