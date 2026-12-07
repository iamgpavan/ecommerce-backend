package com.ecommerce.orderservice.clients;

import java.util.List;

public record StockRequest(List<Item> items) {
    public record Item(Long productId, int quantity) {
    }
}
