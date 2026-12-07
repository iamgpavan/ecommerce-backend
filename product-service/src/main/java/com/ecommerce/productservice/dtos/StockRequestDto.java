package com.ecommerce.productservice.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** Used by order-service to reserve stock at checkout and release it on cancellation. */
public record StockRequestDto(@NotEmpty List<@Valid Item> items) {
    public record Item(@NotNull Long productId, @Min(1) int quantity) {
    }
}
