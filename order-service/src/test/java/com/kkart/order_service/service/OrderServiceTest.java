package com.kkart.order_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import com.kkart.order_service.client.ProductClient;
import com.kkart.order_service.dto.CreateOrderRequest;
import com.kkart.order_service.dto.OrderItemRequest;
import com.kkart.order_service.dto.ProductResponse;
import com.kkart.order_service.entity.Order;
import com.kkart.order_service.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {
    @Mock OrderRepository orders;
    @Mock ProductClient products;
    OrderService service;

    @org.junit.jupiter.api.BeforeEach void setUp() { service = new OrderService(orders, products, "test-service-api-key-secret-value-32-plus"); }

    @Test void createOrderReservesStockAndCalculatesTotals() {
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("25.00"), 5, true));
        when(orders.save(any(Order.class))).thenAnswer(invocation -> {
            Order order = invocation.getArgument(0);
            order.setId(31L);
            order.prePersist();
            return order;
        });
        var result = service.createOrder(8L, new CreateOrderRequest(List.of(new OrderItemRequest(12L, 2)), "  Chennai  "));
        assertEquals(8L, result.userId());
        assertEquals(new BigDecimal("50.00"), result.totalAmount());
        assertEquals(2, result.totalItems());
        assertEquals("Chennai", result.shippingAddress());
        verify(products).reserveStock(anyString(), eq(Map.of(12L, 2)));
    }

    @Test void createOrderRejectsUnavailableProductBeforeReservingStock() {
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("25.00"), 5, false));
        assertThrows(IllegalArgumentException.class, () -> service.createOrder(8L, new CreateOrderRequest(List.of(new OrderItemRequest(12L, 1)), "Chennai")));
        verify(products, never()).reserveStock(anyString(), any());
        verify(orders, never()).save(any());
    }
}
