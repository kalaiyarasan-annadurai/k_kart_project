package com.kkart.product_service.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import com.kkart.product_service.enums.ProductCategory;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "products",
indexes = {
        @Index(name = "idx_product_active", columnList = "active"),
        @Index(name = "idx_product_name", columnList = "name"),
        @Index(name = "idx_product_active_name", columnList = "active,name")
    }
)
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Column(nullable = false, length = 100)
    private String name;
    
    @NotBlank
    @Size(max = 5000)
    @Column(name = "description", nullable = false, length = 5000)
    private String description;


    @NotNull
    @DecimalMin("0.0")
    @Column(nullable = false)
    private BigDecimal price;
    
    @NotBlank
    @Size(max = 100)
    @Column(name = "brand", nullable = false, length = 100)
    private String brand;
    
    @NotNull
//    @Size(max = 100)
    @Column(name = "category", nullable = false, length = 100)
    @Enumerated(EnumType.STRING)
    private ProductCategory category;

    @NotNull
    @Min(0)
    @Column(nullable = false)
    private Integer stockQuantity;

    @Column(nullable = false)
    private Boolean active = true;
    
    /**
     * Optimistic locking support for concurrent updates.
     */
    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}