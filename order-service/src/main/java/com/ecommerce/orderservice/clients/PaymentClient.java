package com.ecommerce.orderservice.clients;

import com.ecommerce.orderservice.exceptions.ServiceUnavailableException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class PaymentClient {

    private final RestClient restClient;

    public PaymentClient(RestClient.Builder loadBalancedBuilder,
                         @Value("${clients.payment-service.url:http://payment-service}") String baseUrl) {
        this.restClient = loadBalancedBuilder.baseUrl(baseUrl).build();
    }

    public PaymentResponse createPayment(CreatePaymentRequest request, String bearerToken) {
        try {
            return restClient.post().uri("/internal/payments")
                    .headers(h -> h.setBearerAuth(bearerToken))
                    .body(request)
                    .retrieve()
                    .body(PaymentResponse.class);
        } catch (ResourceAccessException | RestClientResponseException e) {
            throw new ServiceUnavailableException("payment-service", e);
        }
    }
}
