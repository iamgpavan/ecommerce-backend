package com.ecommerce.orderservice.clients;

import java.math.BigDecimal;

public record ProductDto(Long id, String title, BigDecimal price, int stockQuantity) {
}
