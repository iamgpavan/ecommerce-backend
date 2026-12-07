package com.ecommerce.productservice.services;

import com.ecommerce.productservice.dtos.PageResponse;
import com.ecommerce.productservice.dtos.ProductRequestDto;
import com.ecommerce.productservice.dtos.ProductResponseDto;
import com.ecommerce.productservice.dtos.ProductSearchCriteria;
import org.springframework.data.domain.Pageable;

/**
 * Product catalogue operations. Two implementations exist:
 * {@link SelfProductService} (own MySQL database, the default) and
 * {@link FakeStoreProductService} (proxies https://fakestoreapi.com; the first version of this service).
 * The active one is chosen with the {@code product.source} property.
 */
public interface ProductService {
    ProductResponseDto getProductById(Long id);

    PageResponse<ProductResponseDto> getAllProducts(Pageable pageable);

    PageResponse<ProductResponseDto> searchProducts(ProductSearchCriteria criteria, Pageable pageable);

    ProductResponseDto createProduct(ProductRequestDto request);

    ProductResponseDto updateProduct(Long id, ProductRequestDto request);

    void deleteProduct(Long id);
}
