package com.ecommerce.orderservice.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record AddCartItemRequestDto(@NotNull Long productId, @Min(1) @Max(20) int quantity) {
}
