package com.kkart.order_service.dto;

public record ProductResponse(
	Long id,
    String name,
    Double price,
    Integer stock
    ) {}

