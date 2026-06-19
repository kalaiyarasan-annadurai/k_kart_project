package com.kkart.product_service.exception;

import java.io.Serial;

public class ProductCreationException extends RuntimeException {
	   @Serial
	    private static final long serialVersionUID = 1L;

	    public ProductCreationException(String message) {
	        super(message);
	    }

	    public ProductCreationException(String message, Throwable cause) {
	        super(message, cause);
	    }
	}

