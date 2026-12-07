package com.ecommerce.orderservice.dtos;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record CheckoutRequestDto(@NotNull @Valid AddressDto shippingAddress) {
}
