package com.kkart.order_service.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.kkart.order_service.service.OrderService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("api/orders")
@RequiredArgsConstructor
public class OrderController {

	 @Autowired
	 private  OrderService orderService;

	    @PostMapping("/{id}")
	    public ResponseEntity<String> order(
	            @PathVariable Long id) {
	    	
	    	System.err.print("Product Id in Ordre controller"+id);

	        return ResponseEntity.ok(
	                orderService.placeOrder(id)
	        );
	    }
}
