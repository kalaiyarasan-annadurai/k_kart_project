package com.kkart.product_service.service.impl;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.entity.Product;
import com.kkart.product_service.enums.ProductCategory;
import com.kkart.product_service.exception.ProductAlreadyExistsException;
import com.kkart.product_service.exception.ProductNotFoundException;
import com.kkart.product_service.mapper.ProductMapper;
import com.kkart.product_service.repository.ProductRepository;
import com.kkart.product_service.repository.ProductReviewRepository;
import com.kkart.product_service.request.CreateProductRequest;
import com.kkart.product_service.service.ProductService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductServiceImpl implements ProductService {
    private final ProductRepository repository;
    private final ProductMapper mapper;
    private final ProductReviewRepository reviewRepository;

    @Autowired
    public ProductServiceImpl(
            ProductRepository repository,
            ProductMapper mapper,
            ProductReviewRepository reviewRepository) {
        this.repository = repository;
        this.mapper = mapper;
        this.reviewRepository = reviewRepository;
    }

    public ProductServiceImpl(ProductRepository repository, ProductMapper mapper) {
        this(repository, mapper, null);
    }

    @Override
    public ProductResponse getProduct(Long id) {
        Product p = repository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        Map<Long, RatingSummary> summaries = summarizeRatings(List.of(p));
        return response(p, summaries.get(p.getId()));
    }

    @Override
    @Transactional
    public ProductResponse createProduct(CreateProductRequest r) {
        if (repository.existsByNameIgnoreCaseAndBrandIgnoreCase(r.name().trim(), r.brand().trim())) {
            throw new ProductAlreadyExistsException("Product already exists");
        }
        Product p = new Product();
        apply(p, r);
        p.setActive(r.active() == null || r.active());
        return response(repository.save(p), null);
    }

    @Override
    @Transactional
    public ProductResponse updateProduct(Long id, CreateProductRequest r) {
        Product p = repository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        apply(p, r);
        if (r.active() != null) {
            p.setActive(r.active());
        }
        Product saved = repository.save(p);
        Map<Long, RatingSummary> summaries = summarizeRatings(List.of(saved));
        return response(saved, summaries.get(saved.getId()));
    }

    @Override
    @Transactional
    public void deleteProduct(Long id) {
        Product p = repository.findByIdAndActiveTrue(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
        p.setActive(false);
        repository.save(p);
    }

    @Override
    @Transactional
    public void reserveStock(Map<Long, Integer> quantities) {
        var ordered = quantities.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList();
        for (var entry : ordered) {
            if (entry.getKey() == null
                    || entry.getValue() == null
                    || entry.getValue() < 1
                    || repository.reserveStock(entry.getKey(), entry.getValue()) != 1) {
                throw new IllegalArgumentException("Insufficient stock or unavailable product: " + entry.getKey());
            }
        }
    }

    @Override
    @Transactional
    public void releaseStock(Map<Long, Integer> quantities) {
        var ordered = quantities.entrySet().stream().sorted(Map.Entry.comparingByKey()).toList();
        for (var entry : ordered) {
            if (entry.getKey() == null
                    || entry.getValue() == null
                    || entry.getValue() < 1
                    || repository.releaseStock(entry.getKey(), entry.getValue()) != 1) {
                throw new IllegalArgumentException("Could not release stock for product: " + entry.getKey());
            }
        }
    }

    @Override
    public Page<ProductResponse> search(String term, ProductCategory category, Pageable page) {
        return search(term, category, null, null, false, page);
    }

    @Override
    public Page<ProductResponse> search(
            String term,
            ProductCategory category,
            BigDecimal minPrice,
            BigDecimal maxPrice,
            boolean inStockOnly,
            Pageable page) {
        if (minPrice != null && minPrice.signum() < 0) {
            throw new IllegalArgumentException("Minimum price cannot be negative");
        }
        if (maxPrice != null && maxPrice.signum() < 0) {
            throw new IllegalArgumentException("Maximum price cannot be negative");
        }
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new IllegalArgumentException("Minimum price cannot exceed maximum price");
        }
        Page<Product> results = repository.searchActive(
                term == null ? "" : term.trim(), category, minPrice, maxPrice, inStockOnly, page);
        Map<Long, RatingSummary> summaries = summarizeRatings(results.getContent());
        return results.map(p -> response(p, summaries.get(p.getId())));
    }

    @Override
    public List<ProductResponse> getHomePageProduct() {
        return search(null, null, PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt"))).getContent();
    }

    private Map<Long, RatingSummary> summarizeRatings(List<Product> products) {
        if (reviewRepository == null || products.isEmpty()) {
            return Map.of();
        }
        List<Long> ids = products.stream().map(Product::getId).filter(id -> id != null).toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, RatingSummary> result = new HashMap<>();
        for (Object[] row : reviewRepository.summarizeByProductIds(ids)) {
            Long productId = ((Number) row[0]).longValue();
            long count = ((Number) row[1]).longValue();
            double average = row[2] == null ? 0.0 : Math.round(((Number) row[2]).doubleValue() * 10.0) / 10.0;
            result.put(productId, new RatingSummary(count == 0 ? null : average, count));
        }
        return result;
    }

    private void apply(Product p, CreateProductRequest r) {
        p.setName(r.name().trim());
        p.setDescription(r.description().trim());
        p.setPrice(r.price());
        p.setBrand(r.brand().trim());
        try {
            p.setCategory(ProductCategory.valueOf(r.category().trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown product category: " + r.category());
        }
        p.setStockQuantity(r.stockQuantity());
        p.setImageUrl(r.imageUrl());
    }

    private ProductResponse response(Product p, RatingSummary summary) {
        return new ProductResponse(
                p.getId(),
                p.getName(),
                p.getPrice(),
                p.getStockQuantity(),
                p.getDescription(),
                p.getBrand(),
                p.getCategory(),
                p.getActive(),
                p.getImageUrl(),
                p.getCreatedAt(),
                p.getUpdatedAt(),
                summary == null ? null : summary.averageRating(),
                summary == null ? 0L : summary.reviewCount());
    }

    private record RatingSummary(Double averageRating, long reviewCount) {
    }
}
