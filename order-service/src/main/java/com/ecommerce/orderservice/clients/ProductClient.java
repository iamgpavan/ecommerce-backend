package com.ecommerce.orderservice.clients;

import com.ecommerce.orderservice.exceptions.OutOfStockException;
import com.ecommerce.orderservice.exceptions.ProductNotFoundException;
import com.ecommerce.orderservice.exceptions.ServiceUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class ProductClient {

    private final RestClient restClient;

    public ProductClient(RestClient.Builder loadBalancedBuilder,
                         @Value("${clients.product-service.url:http://product-service}") String baseUrl) {
        this.restClient = loadBalancedBuilder.baseUrl(baseUrl).build();
    }

    public ProductDto getProduct(Long productId) {
        try {
            return restClient.get().uri("/products/{id}", productId).retrieve().body(ProductDto.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new ProductNotFoundException(productId);
        } catch (ResourceAccessException | RestClientResponseException e) {
            throw new ServiceUnavailableException("product-service", e);
        }
    }

    /** All-or-nothing stock reservation, authorised with the customer's own access token. */
    public void reserveStock(StockRequest request, String bearerToken) {
        try {
            restClient.post().uri("/internal/inventory/reserve")
                    .headers(h -> h.setBearerAuth(bearerToken))
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().isSameCodeAs(HttpStatus.CONFLICT)) {
                throw new OutOfStockException();
            }
            if (e.getStatusCode().isSameCodeAs(HttpStatus.NOT_FOUND)) {
                throw new ProductNotFoundException(null);
            }
            throw new ServiceUnavailableException("product-service", e);
        } catch (ResourceAccessException e) {
            throw new ServiceUnavailableException("product-service", e);
        }
    }

    /** Compensation used when the order could not be saved after stock was reserved. */
    public void releaseStock(StockRequest request, String bearerToken) {
        restClient.post().uri("/internal/inventory/release")
                .headers(h -> h.setBearerAuth(bearerToken))
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }
}
