package com.ecommerce.productservice.dtos;

import com.ecommerce.productservice.models.Product;

import java.io.Serializable;
import java.math.BigDecimal;

public record ProductResponseDto(
        Long id,
        String title,
        String description,
        BigDecimal price,
        String imageUrl,
        String category,
        int stockQuantity) implements Serializable {

    public static ProductResponseDto from(Product product) {
        return new ProductResponseDto(
                product.getId(),
                product.getTitle(),
                product.getDescription(),
                product.getPrice(),
                product.getImageUrl(),
                product.getCategory().getName(),
                product.getStockQuantity());
    }

    public static ProductResponseDto from(FakeStoreProductDto dto) {
        return new ProductResponseDto(dto.getId(), dto.getTitle(), dto.getDescription(),
                dto.getPrice(), dto.getImage(), dto.getCategory(), 0);
    }
}
