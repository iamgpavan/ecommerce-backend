package com.ecommerce.productservice.dtos;

import java.math.BigDecimal;

public record ProductSearchCriteria(String query, String category, BigDecimal minPrice, BigDecimal maxPrice) {
}
