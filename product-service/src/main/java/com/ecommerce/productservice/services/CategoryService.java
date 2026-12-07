package com.ecommerce.productservice.services;

import com.ecommerce.productservice.dtos.CategoryDto;
import com.ecommerce.productservice.exceptions.DuplicateCategoryException;
import com.ecommerce.productservice.models.Category;
import com.ecommerce.productservice.repositories.CategoryRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;

    public CategoryService(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> getAll() {
        return categoryRepository.findAll(Sort.by("name")).stream().map(CategoryDto::from).toList();
    }

    @Transactional
    public CategoryDto create(CategoryDto request) {
        if (categoryRepository.existsByNameIgnoreCase(request.name())) {
            throw new DuplicateCategoryException(request.name());
        }
        Category category = new Category(request.name().trim());
        category.setDescription(request.description());
        return CategoryDto.from(categoryRepository.save(category));
    }
}
