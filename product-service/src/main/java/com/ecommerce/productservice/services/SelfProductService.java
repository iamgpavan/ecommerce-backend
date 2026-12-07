package com.ecommerce.productservice.services;

import com.ecommerce.productservice.dtos.PageResponse;
import com.ecommerce.productservice.dtos.ProductRequestDto;
import com.ecommerce.productservice.dtos.ProductResponseDto;
import com.ecommerce.productservice.dtos.ProductSearchCriteria;
import com.ecommerce.productservice.exceptions.CategoryNotFoundException;
import com.ecommerce.productservice.exceptions.ProductNotFoundException;
import com.ecommerce.productservice.models.Category;
import com.ecommerce.productservice.models.Product;
import com.ecommerce.productservice.repositories.CategoryRepository;
import com.ecommerce.productservice.repositories.ProductRepository;
import com.ecommerce.productservice.repositories.ProductSpecifications;
import com.ecommerce.productservice.config.CacheConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "product.source", havingValue = "db", matchIfMissing = true)
public class SelfProductService implements ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public SelfProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    /** Read-through cache: hits are served from Redis without touching MySQL. */
    @Override
    @Cacheable(cacheNames = CacheConfig.PRODUCTS, key = "#id")
    @Transactional(readOnly = true)
    public ProductResponseDto getProductById(Long id) {
        return productRepository.findWithCategoryById(id)
                .map(ProductResponseDto::from)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponseDto> getAllProducts(Pageable pageable) {
        return PageResponse.from(productRepository.findAll(pageable).map(ProductResponseDto::from));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<ProductResponseDto> searchProducts(ProductSearchCriteria criteria, Pageable pageable) {
        return PageResponse.from(productRepository
                .findAll(ProductSpecifications.matching(criteria), pageable)
                .map(ProductResponseDto::from));
    }

    @Override
    @Transactional
    public ProductResponseDto createProduct(ProductRequestDto request) {
        Product product = new Product();
        apply(product, request);
        return ProductResponseDto.from(productRepository.save(product));
    }

    @Override
    @CacheEvict(cacheNames = CacheConfig.PRODUCTS, key = "#id")
    @Transactional
    public ProductResponseDto updateProduct(Long id, ProductRequestDto request) {
        Product product = productRepository.findById(id).orElseThrow(() -> new ProductNotFoundException(id));
        apply(product, request);
        return ProductResponseDto.from(productRepository.save(product));
    }

    @Override
    @CacheEvict(cacheNames = CacheConfig.PRODUCTS, key = "#id")
    @Transactional
    public void deleteProduct(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ProductNotFoundException(id);
        }
        productRepository.deleteById(id);
    }

    private void apply(Product product, ProductRequestDto request) {
        Category category = categoryRepository.findByNameIgnoreCase(request.category())
                .orElseThrow(() -> new CategoryNotFoundException(request.category()));
        product.setTitle(request.title());
        product.setDescription(request.description());
        product.setPrice(request.price());
        product.setImageUrl(request.imageUrl());
        product.setCategory(category);
        product.setStockQuantity(request.stockQuantity());
    }
}
