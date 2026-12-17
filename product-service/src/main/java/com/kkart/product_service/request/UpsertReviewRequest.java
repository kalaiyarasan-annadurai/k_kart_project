package com.kkart.product_service.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpsertReviewRequest(
        @NotNull @Min(1) @Max(5) Integer rating,
        @Size(max = 120) String title,
        @NotBlank @Size(max = 2000) String comment) {
}
