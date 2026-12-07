package com.ecommerce.paymentservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param gateway       active gateway for new payments: mock, razorpay or stripe
 * @param publicBaseUrl URL customers reach the API gateway on (used for the mock checkout page)
 * @param callbackUrl   where the customer's browser is sent after paying (the storefront)
 */
@ConfigurationProperties(prefix = "payment")
public record PaymentProperties(String gateway, String publicBaseUrl, String callbackUrl,
                                Razorpay razorpay, Stripe stripe) {

    public record Razorpay(String baseUrl, String keyId, String keySecret, String webhookSecret) {
    }

    public record Stripe(String baseUrl, String secretKey, String webhookSecret, long webhookToleranceSeconds) {
    }
}
