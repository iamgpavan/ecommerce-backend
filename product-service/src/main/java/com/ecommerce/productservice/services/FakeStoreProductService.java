package com.ecommerce.productservice.services;

import com.ecommerce.productservice.clients.FakeStoreClient;
import com.ecommerce.productservice.dtos.FakeStoreProductDto;
import com.ecommerce.productservice.dtos.PageResponse;
import com.ecommerce.productservice.dtos.ProductRequestDto;
import com.ecommerce.productservice.dtos.ProductResponseDto;
import com.ecommerce.productservice.dtos.ProductSearchCriteria;
import com.ecommerce.productservice.exceptions.ProductNotFoundException;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;

/**
 * First version of the product service: proxies the public FakeStore API.
 * Kept as a pluggable implementation (product.source=fakestore) for demos without a database.
 */
@Service
@ConditionalOnProperty(name = "product.source", havingValue = "fakestore")
public class FakeStoreProductService implements ProductService {

    private final FakeStoreClient fakeStoreClient;

    public FakeStoreProductService(FakeStoreClient fakeStoreClient) {
        this.fakeStoreClient = fakeStoreClient;
    }

    @Override
    public ProductResponseDto getProductById(Long id) {
        FakeStoreProductDto dto = fakeStoreClient.getProduct(id);
        if (dto == null) {
            throw new ProductNotFoundException(id);
        }
        return ProductResponseDto.from(dto);
    }

    @Override
    public PageResponse<ProductResponseDto> getAllProducts(Pageable pageable) {
        List<ProductResponseDto> all = Arrays.stream(fakeStoreClient.getAllProducts())
                .map(ProductResponseDto::from)
                .toList();
        int from = (int) Math.min(pageable.getOffset(), all.size());
        int to = Math.min(from + pageable.getPageSize(), all.size());
        return PageResponse.from(new PageImpl<>(all.subList(from, to), pageable, all.size()));
    }

    @Override
    public PageResponse<ProductResponseDto> searchProducts(ProductSearchCriteria criteria, Pageable pageable) {
        throw new UnsupportedOperationException("Search is not supported by the FakeStore source");
    }

    @Override
    public ProductResponseDto createProduct(ProductRequestDto request) {
        FakeStoreProductDto dto = new FakeStoreProductDto();
        dto.setTitle(request.title());
        dto.setDescription(request.description());
        dto.setPrice(request.price());
        dto.setImage(request.imageUrl());
        dto.setCategory(request.category());
        return ProductResponseDto.from(fakeStoreClient.createProduct(dto));
    }

    @Override
    public ProductResponseDto updateProduct(Long id, ProductRequestDto request) {
        throw new UnsupportedOperationException("Update is not supported by the FakeStore source");
    }

    @Override
    public void deleteProduct(Long id) {
        throw new UnsupportedOperationException("Delete is not supported by the FakeStore source");
    }
}
