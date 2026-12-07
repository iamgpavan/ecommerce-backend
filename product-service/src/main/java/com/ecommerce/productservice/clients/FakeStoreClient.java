package com.ecommerce.productservice.clients;

import com.ecommerce.productservice.dtos.FakeStoreProductDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
@ConditionalOnProperty(name = "product.source", havingValue = "fakestore")
public class FakeStoreClient {

    private final RestClient restClient;

    public FakeStoreClient(RestClient.Builder builder,
                           @Value("${fakestore.base-url:https://fakestoreapi.com}") String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public FakeStoreProductDto getProduct(Long id) {
        return restClient.get().uri("/products/{id}", id).retrieve().body(FakeStoreProductDto.class);
    }

    public FakeStoreProductDto[] getAllProducts() {
        return restClient.get().uri("/products").retrieve().body(FakeStoreProductDto[].class);
    }

    public FakeStoreProductDto createProduct(FakeStoreProductDto dto) {
        return restClient.post().uri("/products").body(dto).retrieve().body(FakeStoreProductDto.class);
    }
}
