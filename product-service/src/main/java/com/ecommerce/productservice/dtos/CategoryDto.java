package com.ecommerce.productservice.dtos;

import com.ecommerce.productservice.models.Category;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CategoryDto(Long id, @NotBlank @Size(max = 100) String name, @Size(max = 500) String description) {
    public static CategoryDto from(Category category) {
        return new CategoryDto(category.getId(), category.getName(), category.getDescription());
    }
}
