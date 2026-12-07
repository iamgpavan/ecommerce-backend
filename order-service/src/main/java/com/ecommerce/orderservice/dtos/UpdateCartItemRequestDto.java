package com.ecommerce.orderservice.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UpdateCartItemRequestDto(@Min(1) @Max(20) int quantity) {
}
