package com.kkart.order_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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

    @Test void createOrderAggregatesDuplicateProductLinesBeforeValidatingStock() {
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("25.00"), 3, true));
        assertThrows(IllegalArgumentException.class, () -> service.createOrder(8L, new CreateOrderRequest(
                List.of(new OrderItemRequest(12L, 2), new OrderItemRequest(12L, 2)), "Chennai")));
        verify(products, never()).reserveStock(anyString(), any());
        verify(orders, never()).save(any());
    }

    @Test void createOrderReleasesReservedStockIfSavingOrderFails() {
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("25.00"), 5, true));
        when(orders.save(any(Order.class))).thenThrow(new IllegalStateException("DB write failed"));
        assertThrows(IllegalStateException.class, () -> service.createOrder(8L, new CreateOrderRequest(List.of(new OrderItemRequest(12L, 2)), "Chennai")));
        verify(products).reserveStock(anyString(), eq(Map.of(12L, 2)));
        verify(products).releaseStock(anyString(), eq(Map.of(12L, 2)));
    }

    @Test void purchaseCheckExcludesCancelledOrdersAndValidatesServiceKey() {
        when(orders.existsByUserIdAndProductIdAndStatusNot(8L, 12L, com.kkart.order_service.enums.OrderStatus.CANCELLED))
                .thenReturn(true);
        assertTrue(service.hasPurchasedProduct(8L, 12L));
        assertTrue(service.isValidServiceKey("test-service-api-key-secret-value-32-plus"));
        assertFalse(service.isValidServiceKey("wrong-key"));
    }

    @Test void customerCanCancelPlacedOrderAndRestoreStock() {
        var order = Order.builder()
                .id(44L).orderNumber("ORD-11112222").userId(8L)
                .status(com.kkart.order_service.enums.OrderStatus.PLACED)
                .totalAmount(new BigDecimal("50.00")).totalItems(2).currency("INR").shippingAddress("Chennai")
                .items(List.of(com.kkart.order_service.entity.OrderItem.builder()
                        .productId(12L).productName("Headphones").quantity(2)
                        .unitPrice(new BigDecimal("25.00")).totalPrice(new BigDecimal("50.00")).build()))
                .build();
        when(orders.findByIdAndUserId(44L, 8L)).thenReturn(Optional.of(order));
        when(orders.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        var cancelled = service.cancelOrder(8L, 44L);
        assertEquals("CANCELLED", cancelled.status());
        verify(products).releaseStock(anyString(), eq(Map.of(12L, 2)));
    }

    @Test void cannotCancelShippedOrder() {
        var order = Order.builder()
                .id(45L).orderNumber("ORD-11113333").userId(8L)
                .status(com.kkart.order_service.enums.OrderStatus.SHIPPED)
                .totalAmount(new BigDecimal("50.00")).totalItems(2).currency("INR").shippingAddress("Chennai")
                .items(List.of()).build();
        when(orders.findByIdAndUserId(45L, 8L)).thenReturn(Optional.of(order));

        assertThrows(IllegalArgumentException.class, () -> service.cancelOrder(8L, 45L));
        verify(products, never()).releaseStock(anyString(), any());
    }

    @Test void adminCanAdvanceOrderStatusAndRejectInvalidTransition() {
        var order = Order.builder()
                .id(46L).orderNumber("ORD-11114444").userId(8L)
                .status(com.kkart.order_service.enums.OrderStatus.PLACED)
                .totalAmount(new BigDecimal("50.00")).totalItems(1).currency("INR").shippingAddress("Chennai")
                .items(List.of()).build();
        when(orders.findById(46L)).thenReturn(Optional.of(order));
        when(orders.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        var shipped = service.updateStatus(46L, com.kkart.order_service.enums.OrderStatus.SHIPPED);
        assertEquals("SHIPPED", shipped.status());

        assertThrows(IllegalArgumentException.class,
                () -> service.updateStatus(46L, com.kkart.order_service.enums.OrderStatus.PLACED));
    }

    @Test void createOrderAppliesCouponAndReleasesUsageOnPersistenceFailure() {
        CouponService coupons = mock(CouponService.class);
        OrderService couponOrderService = new OrderService(orders, products, coupons, "test-service-api-key-secret-value-32-plus");
        when(products.getProduct(12L)).thenReturn(new ProductResponse(12L, "Headphones", new BigDecimal("100.00"), 5, true));
        when(coupons.evaluate("SAVE20", new BigDecimal("200.00")))
                .thenReturn(new CouponService.AppliedCoupon("SAVE20", new BigDecimal("40.00")));
        when(coupons.consumeForOrder("SAVE20", new BigDecimal("200.00")))
                .thenReturn(new CouponService.AppliedCoupon("SAVE20", new BigDecimal("40.00")));
        when(orders.save(any(Order.class))).thenThrow(new IllegalStateException("DB error"));

        assertThrows(IllegalStateException.class, () -> couponOrderService.createOrder(
                8L, new CreateOrderRequest(List.of(new OrderItemRequest(12L, 2)), "Chennai", "SAVE20")));
        verify(products).releaseStock(anyString(), eq(Map.of(12L, 2)));
        verify(coupons).releaseUsage("SAVE20");
    }
}
