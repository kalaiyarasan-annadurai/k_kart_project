package com.kkart.order_service.service;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.kkart.order_service.client.ProductClient;
import com.kkart.order_service.dto.CreateOrderRequest;
import com.kkart.order_service.dto.OrderItemRequest;
import com.kkart.order_service.dto.OrderItemResponse;
import com.kkart.order_service.dto.OrderResponse;
import com.kkart.order_service.dto.ProductResponse;
import com.kkart.order_service.entity.Order;
import com.kkart.order_service.entity.OrderItem;
import com.kkart.order_service.enums.OrderStatus;
import com.kkart.order_service.repository.OrderRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    private final OrderRepository orderRepository;

    private final ProductClient productClient;

    public OrderResponse createOrder(
            CreateOrderRequest request) {

        BigDecimal totalAmount = BigDecimal.ZERO;

        int totalItems = 0;

        List<OrderItem> orderItems = new ArrayList<>();

        List<OrderItemResponse> itemResponses =
                new ArrayList<>();

        for (OrderItemRequest itemRequest : request.items()) {

            if (itemRequest.quantity() <= 0) {
                throw new RuntimeException(
                        "Quantity must be greater than zero"
                );
            }

            ProductResponse product =
                    productClient.getProduct(
                            itemRequest.productId()
                    );

            if (product == null) {
                throw new RuntimeException(
                        "Product not found : "
                                + itemRequest.productId()
                );
            }

            BigDecimal itemTotal =
                    product.price()
                            .multiply(
                                    BigDecimal.valueOf(
                                            itemRequest.quantity()
                                    )
                            );

            OrderItem orderItem =
                    OrderItem.builder()
                            .productId(product.id())
                            .productName(product.name())  
                            .quantity(itemRequest.quantity())
                            .unitPrice(product.price())
                            .totalPrice(itemTotal)
                            .build();

            orderItems.add(orderItem);

            totalAmount =
                    totalAmount.add(itemTotal);

            totalItems += itemRequest.quantity();

            itemResponses.add(
                    new OrderItemResponse(
                            product.id(),
                            product.name(),
                            itemRequest.quantity(),
                            product.price(),
                            itemTotal
                    )
            );
        }

        Order order =
                Order.builder()
                        .orderNumber(
                                generateOrderNumber()
                        )
                        .userId(request.userId())
                        .status(OrderStatus.PLACED)
                        .currency("INR")
                        .totalAmount(totalAmount)
                        .totalItems(totalItems)
                        .build();

        orderItems.forEach(
                item -> item.setOrder(order)
        );

        order.setItems(orderItems);

        Order savedOrder =
                orderRepository.save(order);

        return new OrderResponse(
                savedOrder.getId(),
                savedOrder.getOrderNumber(),
                savedOrder.getUserId(),
                savedOrder.getStatus().name(),
                savedOrder.getTotalAmount(),
                savedOrder.getTotalItems(),
                itemResponses,
                savedOrder.getCreatedAt()
        );
    }

    private String generateOrderNumber() {

        return "ORD-"
                + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase();
    }
}