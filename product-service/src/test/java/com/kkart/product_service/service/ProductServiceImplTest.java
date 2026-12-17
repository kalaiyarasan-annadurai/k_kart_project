package com.kkart.product_service.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;

import com.kkart.product_service.entity.Product;
import com.kkart.product_service.enums.ProductCategory;
import com.kkart.product_service.exception.ProductAlreadyExistsException;
import com.kkart.product_service.mapper.ProductMapper;
import com.kkart.product_service.repository.ProductRepository;
import com.kkart.product_service.repository.ProductReviewRepository;
import com.kkart.product_service.request.CreateProductRequest;
import com.kkart.product_service.service.impl.ProductServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProductServiceImplTest {
    @Mock ProductRepository repository;
    @Mock ProductMapper mapper;
    @Mock ProductReviewRepository reviewRepository;
    @InjectMocks ProductServiceImpl service;

    @Test void createTrimsFieldsAndPersistsProduct() {
        when(repository.existsByNameIgnoreCaseAndBrandIgnoreCase("Phone X", "Acme")).thenReturn(false);
        when(repository.save(any(Product.class))).thenAnswer(invocation -> {
            Product product = invocation.getArgument(0);
            return product;
        });
        var result = service.createProduct(new CreateProductRequest(" Phone X ", " Description ", new BigDecimal("99.50"), " Acme ", "mobile", 4, null, null));
        assertEquals("Phone X", result.name());
        assertEquals("Acme", result.brand());
        assertEquals(ProductCategory.MOBILE, result.category());
        assertTrue(result.active());
        assertEquals(4, result.stockQuantity());
    }

    @Test void duplicateProductIsRejectedBeforeSaving() {
        when(repository.existsByNameIgnoreCaseAndBrandIgnoreCase("Phone X", "Acme")).thenReturn(true);
        var request = new CreateProductRequest("Phone X", "Description", new BigDecimal("99.50"), "Acme", "MOBILE", 4, null, null);
        assertThrows(ProductAlreadyExistsException.class, () -> service.createProduct(request));
        verify(repository, never()).save(any());
    }

    @Test void stockReservationRejectsUnavailableInventory() {
        when(repository.reserveStock(9L, 2)).thenReturn(0);
        assertThrows(IllegalArgumentException.class, () -> service.reserveStock(Map.of(9L, 2)));
    }

    @Test void reserveAndReleaseStockProcessProductIdsInSortedOrder() {
        when(repository.reserveStock(2L, 1)).thenReturn(1);
        when(repository.reserveStock(5L, 3)).thenReturn(1);
        when(repository.releaseStock(2L, 1)).thenReturn(1);
        when(repository.releaseStock(5L, 3)).thenReturn(1);

        var quantities = new java.util.LinkedHashMap<Long, Integer>();
        quantities.put(5L, 3);
        quantities.put(2L, 1);

        service.reserveStock(quantities);
        service.releaseStock(quantities);

        var inOrder = inOrder(repository);
        inOrder.verify(repository).reserveStock(2L, 1);
        inOrder.verify(repository).reserveStock(5L, 3);
        inOrder.verify(repository).releaseStock(2L, 1);
        inOrder.verify(repository).releaseStock(5L, 3);
    }

    @Test void searchRejectsInvalidPriceRangeAndForwardsValidFilters() {
        assertThrows(IllegalArgumentException.class, () -> service.search(
                "phone", ProductCategory.MOBILE, new BigDecimal("500"), new BigDecimal("100"), false,
                org.springframework.data.domain.PageRequest.of(0, 12)));
        verify(repository, never()).searchActive(any(), any(), any(), any(), anyBoolean(), any());

        var page = new org.springframework.data.domain.PageImpl<Product>(java.util.List.of());
        var pageable = org.springframework.data.domain.PageRequest.of(0, 12);
        when(repository.searchActive("phone", ProductCategory.MOBILE, new BigDecimal("100"), new BigDecimal("500"), true, pageable))
                .thenReturn(page);
        service.search("phone", ProductCategory.MOBILE, new BigDecimal("100"), new BigDecimal("500"), true, pageable);
        verify(repository).searchActive("phone", ProductCategory.MOBILE, new BigDecimal("100"), new BigDecimal("500"), true, pageable);
    }
}
