package com.ecommerce.apigateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"eureka.client.enabled=false",
                "spring.cloud.gateway.default-filters=",
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:0/jwks.json"})
class ApiGatewayApplicationTests {

    @Autowired
    private WebTestClient webTestClient;

    @Test
    void protectedRouteWithoutTokenIsRejected() {
        webTestClient.get().uri("/api/orders").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void unknownPathIsDenied() {
        webTestClient.get().uri("/internal/inventory/reserve").exchange()
                .expectStatus().is4xxClientError();
    }

    @Test
    void responsesCarryRequestId() {
        webTestClient.get().uri("/actuator/health").exchange()
                .expectHeader().exists("X-Request-Id");
    }
}
