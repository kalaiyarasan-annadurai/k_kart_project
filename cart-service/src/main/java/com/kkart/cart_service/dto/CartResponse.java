package com.kkart.cart_service.dto;
import java.math.BigDecimal; import java.util.List;
public record CartResponse(String cartId,List<CartItemResponse> items,BigDecimal total) {}
