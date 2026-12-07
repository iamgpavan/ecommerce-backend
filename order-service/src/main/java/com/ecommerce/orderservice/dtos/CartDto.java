package com.ecommerce.orderservice.dtos;

import java.math.BigDecimal;
import java.util.List;

public record CartDto(List<Item> items, BigDecimal subtotal) {
    public record Item(Long productId, String title, BigDecimal unitPrice, int quantity, BigDecimal lineTotal,
                       boolean inStock) {
    }
}
