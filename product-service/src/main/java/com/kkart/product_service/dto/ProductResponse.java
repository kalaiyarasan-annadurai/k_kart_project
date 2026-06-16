package com.kkart.product_service.dto;

public record ProductResponse(
		Long id,
	    String name,
	    Double price,
	    Integer stock
		) {

}
