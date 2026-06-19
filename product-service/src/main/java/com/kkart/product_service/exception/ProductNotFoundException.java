package com.kkart.product_service.exception;

import java.io.Serial;

public class ProductNotFoundException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    private final String errorCode;

    public ProductNotFoundException(String message) {
        super(message);
        this.errorCode = "PRODUCT_NOT_FOUND";
    }

    public ProductNotFoundException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "PRODUCT_NOT_FOUND";
    }

    public ProductNotFoundException(Long productId) {
        super("Product not found with id: " + productId);
        this.errorCode = "PRODUCT_NOT_FOUND";
    }

    public String getErrorCode() {
        return errorCode;
    }
}