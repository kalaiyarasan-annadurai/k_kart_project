package com.kkart.product_service.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import com.kkart.product_service.entity.Product;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    /**
     * Find active product by id.
     */
    Optional<Product> findByIdAndActiveTrue(Long id);

    /**
     * Paginated active products.
     */
    Page<Product> findByActiveTrue(Pageable pageable);

    /**
     * Check product existence.
     */
    boolean existsByIdAndActiveTrue(Long id);

    /**
     * Search products by name.
     */
    Page<Product> findByNameContainingIgnoreCaseAndActiveTrue(
            String name,
            Pageable pageable);

    /**
     * Lightweight active product query.
     */
    @Query("""
            SELECT p
            FROM Product p
            WHERE p.active = true
            """)
    List<Product> findAllActiveProducts();
    
    boolean existsByNameIgnoreCaseAndBrandIgnoreCase(String name, String brand);
}