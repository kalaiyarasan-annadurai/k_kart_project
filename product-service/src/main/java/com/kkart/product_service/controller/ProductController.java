package com.kkart.product_service.controller;

import com.kkart.product_service.dto.response.ProductResponse;
import com.kkart.product_service.enums.ProductCategory;
import com.kkart.product_service.request.CreateProductRequest;
import com.kkart.product_service.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/v1/products")
@Validated
public class ProductController {
    private final ProductService service;
    private final String serviceApiKey;
    public ProductController(ProductService service, @Value("${app.service-api-key}") String serviceApiKey) { this.service = service; if (serviceApiKey.getBytes(StandardCharsets.UTF_8).length < 32) throw new IllegalStateException("SERVICE_API_KEY must contain at least 32 UTF-8 bytes"); this.serviceApiKey = serviceApiKey; }
    @GetMapping public Page<ProductResponse> search(@RequestParam(required=false) String q, @RequestParam(required=false) String category,
        @RequestParam(required=false) BigDecimal minPrice, @RequestParam(required=false) BigDecimal maxPrice,
        @RequestParam(defaultValue="false") boolean inStock,
        @RequestParam(defaultValue="0") @Min(0) int page, @RequestParam(defaultValue="12") @Min(1) int size,
        @RequestParam(defaultValue="createdAt") String sort, @RequestParam(defaultValue="desc") String direction) {
        if (size > 50) throw new IllegalArgumentException("Page size cannot exceed 50");
        if (!List.of("name", "price", "createdAt").contains(sort)) throw new IllegalArgumentException("Unsupported sort field");
        ProductCategory cat = category == null || category.isBlank() ? null : ProductCategory.valueOf(category.trim().toUpperCase(Locale.ROOT));
        Sort ordering = Sort.by("asc".equalsIgnoreCase(direction) ? Sort.Direction.ASC : Sort.Direction.DESC, sort);
        return service.search(q, cat, minPrice, maxPrice, inStock, PageRequest.of(page, size, ordering));
    }
    @GetMapping("/{id}") public ProductResponse get(@PathVariable @Min(1) Long id) { return service.getProduct(id); }
    @GetMapping("/get-home-page-products") public List<ProductResponse> home() { return service.getHomePageProduct(); }
    @PostMapping("/internal/reservations") public ResponseEntity<Void> reserve(@NotEmpty @RequestBody Map<Long, Integer> quantities, @RequestHeader(value="X-Service-Key", required=false) String key) {
        verifyServiceKey(key);
        service.reserveStock(quantities); return ResponseEntity.noContent().build();
    }
    @PostMapping("/internal/reservations/release") public ResponseEntity<Void> release(@NotEmpty @RequestBody Map<Long, Integer> quantities, @RequestHeader(value="X-Service-Key", required=false) String key) {
        verifyServiceKey(key);
        service.releaseStock(quantities); return ResponseEntity.noContent().build();
    }
    private void verifyServiceKey(String key) {
        byte[] expected = serviceApiKey.getBytes(StandardCharsets.UTF_8);
        byte[] supplied = key == null ? new byte[0] : key.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, supplied)) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid service key");
    }
    @PostMapping public ResponseEntity<ProductResponse> create(@Valid @RequestBody CreateProductRequest request) { return ResponseEntity.status(HttpStatus.CREATED).body(service.createProduct(request)); }
    @PutMapping("/{id}") public ProductResponse update(@PathVariable @Min(1) Long id, @Valid @RequestBody CreateProductRequest request) { return service.updateProduct(id, request); }
    @DeleteMapping("/{id}") public ResponseEntity<Void> delete(@PathVariable @Min(1) Long id) { service.deleteProduct(id); return ResponseEntity.noContent().build(); }
}
