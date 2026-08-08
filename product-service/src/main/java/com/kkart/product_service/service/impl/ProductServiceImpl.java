package com.kkart.product_service.service.impl;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.entity.Product;
import com.kkart.product_service.enums.ProductCategory;
import com.kkart.product_service.exception.ProductAlreadyExistsException;
import com.kkart.product_service.exception.ProductCreationException;
import com.kkart.product_service.exception.ProductNotFoundException;
import com.kkart.product_service.mapper.ProductMapper;
import com.kkart.product_service.repository.ProductRepository;
import com.kkart.product_service.request.CreateProductRequest;
import com.kkart.product_service.service.ProductService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.util.Collections;
import java.util.List;

import org.springframework.cache.annotation.Cacheable;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {

    private final ProductRepository productRepository;
    private final ProductMapper productMapper;


    @Override
    @Cacheable(
            value = "product-cache",
            key = "#productId",
            unless = "#result == null"
    )
    public ProductResponse getProduct(Long productId) {

        long startTime = System.currentTimeMillis();

        try {

            log.info("Fetching product. productId={}", productId);

            Product product = productRepository
                    .findByIdAndActiveTrue(productId)
                    .orElseThrow(() -> {
                        log.warn("Product not found. productId={}", productId);
                        return new ProductNotFoundException(
                                "Product not found with id : " + productId);
                    });

            ProductResponse response = mapToResponse(product);

            log.info(
                    "Product fetched successfully. productId={}, executionTime={} ms",
                    productId,
                    System.currentTimeMillis() - startTime
            );

            return response;

        } catch (ProductNotFoundException ex) {

            throw ex;

        } catch (DataAccessException ex) {

            log.error(
                    "Database error while fetching product. productId={}",
                    productId,
                    ex
            );

            throw new RuntimeException(
                    "Unable to fetch product currently. Please try again later.",
                    ex
            );

        } catch (Exception ex) {

            log.error(
                    "Unexpected error while fetching product. productId={}",
                    productId,
                    ex
            );

            throw new RuntimeException(
                    "Internal server error",
                    ex
            );
        }
    }

    private ProductResponse mapToResponse(Product product) {

        return ProductResponse.builder()
                .id(product.getId())
                .name(product.getName())
                .price(product.getPrice())
                .stockQuantity(product.getStockQuantity())
                .active(product.getActive())
                .build();
    }

	@Override
    @Transactional

	public ProductResponse createProduct(CreateProductRequest request) {
		try {

            log.info(
                    "Creating product. name={}, brand={}",
                    request.name(),
                    request.brand());

            boolean exists =
                    productRepository
                            .existsByNameIgnoreCaseAndBrandIgnoreCase(
                                    request.name(),
                                    request.brand());

            if (exists) {
                throw new ProductAlreadyExistsException(
                        "Product already exists");
            }

            Product product = Product.builder()
                    .name(request.name().trim())
                    .description(request.description().trim())
                    .price(request.price())
                    .brand(request.brand().trim())
                    .category(ProductCategory.APPLIANCES)
                    .stockQuantity(request.stockQuantity())
                    .active(Boolean.TRUE.equals(request.active()))
                    .build();

            Product savedProduct =
                    productRepository.save(product);

            log.info(
                    "Product created successfully. productId={}",
                    savedProduct.getId());

            return productMapper.toResponse(savedProduct);

        } catch (ProductAlreadyExistsException ex) {

            throw ex;

        } catch (Exception ex) {

            log.error(
                    "Error creating product. name={}",
                    request.name(),
                    ex);

            throw new ProductCreationException(
                    "Unable to create product",
                    ex);
        }
    }

	@Override
	@Transactional(readOnly = true)
	public List<ProductResponse> getHomePageProduct() {

	    List<Product> products = productRepository.findAll();

	    if (products.isEmpty()) {
	        return Collections.emptyList();
	    }

	    return productMapper.toResponseList(
	            products.stream()
//	                    .filter(Product::isActive)
	                    .toList()
	    );
	
}}
