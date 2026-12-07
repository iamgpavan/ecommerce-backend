package com.ecommerce.paymentservice.gateways;

import com.ecommerce.paymentservice.models.Payment;
import com.ecommerce.paymentservice.models.PaymentStatus;

import java.util.Map;

/**
 * Strategy interface over payment providers. Adding a provider means adding one implementation;
 * the rest of the service only sees links, references and outcomes.
 */
public interface PaymentGateway {

    String name();

    /** Creates a hosted payment page for the payment and returns the provider's reference and URL. */
    GatewayLink createLink(Payment payment, String customerEmail, String customerName);

    /**
     * Verifies the webhook signature and extracts the outcome.
     *
     * @param headers request headers with lower-case names
     * @return the outcome, or null for event types this service does not act on
     * @throws com.ecommerce.paymentservice.exceptions.InvalidWebhookException if the signature is wrong
     */
    WebhookOutcome parseWebhook(Map<String, String> headers, String body);

    record GatewayLink(String reference, String url) {
    }

    record WebhookOutcome(String reference, PaymentStatus status, String reason) {
    }
}
