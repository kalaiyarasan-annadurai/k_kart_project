package com.kkart.cart_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Optional;

import com.kkart.cart_service.client.ProductClient;
import com.kkart.cart_service.dto.AddCartItemRequest;
import com.kkart.cart_service.dto.ProductResponse;
import com.kkart.cart_service.entity.Cart;
import com.kkart.cart_service.repository.CartRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {
    @Mock CartRepository carts;
    @Mock ProductClient products;
    @InjectMocks CartService service;

    @Test void addValidItemChecksInventoryAndReturnsCalculatedTotal() {
        when(carts.findById("cart-1")).thenReturn(Optional.empty());
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("25.00"), 5, true));
        when(carts.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var cart = service.add("cart-1", new AddCartItemRequest(12L, 2));
        assertEquals("cart-1", cart.cartId());
        assertEquals(1, cart.items().size());
        assertEquals(2, cart.items().get(0).quantity());
        assertEquals(new BigDecimal("50.00"), cart.total());
    }

    @Test void addRejectsQuantityAboveAvailableStock() {
        when(carts.findById("cart-1")).thenReturn(Optional.empty());
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("25.00"), 1, true));
        assertThrows(IllegalArgumentException.class, () -> service.add("cart-1", new AddCartItemRequest(12L, 2)));
        verify(carts, never()).save(any());
    }
}
