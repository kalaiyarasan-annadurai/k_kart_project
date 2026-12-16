package com.kkart.product_service.request;
import java.math.BigDecimal; import jakarta.validation.constraints.*;
public record CreateProductRequest(@NotBlank @Size(max=100) String name,@NotBlank @Size(max=5000) String description,@NotNull @DecimalMin("0.01") BigDecimal price,@NotBlank @Size(max=100) String brand,@NotBlank String category,@NotNull @Min(0) Integer stockQuantity,@Size(max=1000) String imageUrl,Boolean active) {}
