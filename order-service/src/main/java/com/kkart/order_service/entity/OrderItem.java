package com.kkart.order_service.entity;

import java.math.BigDecimal;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "order_items")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
        name = "product_id",
        nullable = false
    )
    private Long productId;

    @Column(
        name = "product_name",
        nullable = false,
        length = 255
    )
    private String productName;

    @Column(
        nullable = false
    )
    private Integer quantity;

    @Column(
        name = "unit_price",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal unitPrice;

    @Column(
        name = "total_price",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal totalPrice;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "order_id",
        nullable = false
    )
    private Order order;
}