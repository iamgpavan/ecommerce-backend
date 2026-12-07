package com.ecommerce.paymentservice.gateways;

import com.ecommerce.paymentservice.config.PaymentProperties;
import com.ecommerce.paymentservice.exceptions.GatewayException;
import com.ecommerce.paymentservice.exceptions.InvalidWebhookException;
import com.ecommerce.paymentservice.models.Payment;
import com.ecommerce.paymentservice.models.PaymentStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.util.Arrays;
import java.util.Map;

/**
 * Stripe Checkout Sessions (https://docs.stripe.com/api/checkout/sessions).
 * Webhooks carry "Stripe-Signature: t=timestamp,v1=hmac" where hmac = HMAC-SHA256(secret, t + "." + body).
 */
@Component
public class StripePaymentGateway implements PaymentGateway {

    public static final String NAME = "stripe";

    private final PaymentProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public StripePaymentGateway(PaymentProperties properties, RestClient.Builder builder, ObjectMapper objectMapper,
                                Clock clock) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.clock = clock;
        this.restClient = builder.clone()
                .baseUrl(properties.stripe().baseUrl())
                .defaultHeaders(h -> h.setBearerAuth(properties.stripe().secretKey() == null ? "" : properties.stripe().secretKey()))
                .build();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public GatewayLink createLink(Payment payment, String customerEmail, String customerName) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("mode", "payment");
        form.add("success_url", properties.callbackUrl() + "?status=success");
        form.add("cancel_url", properties.callbackUrl() + "?status=cancelled");
        form.add("customer_email", customerEmail);
        form.add("client_reference_id", String.valueOf(payment.getId()));
        form.add("line_items[0][quantity]", "1");
        form.add("line_items[0][price_data][currency]", payment.getCurrency().toLowerCase());
        form.add("line_items[0][price_data][unit_amount]",
                String.valueOf(RazorpayPaymentGateway.toMinorUnits(payment.getAmount())));
        form.add("line_items[0][price_data][product_data][name]", "Order #" + payment.getOrderId());
        try {
            JsonNode response = restClient.post().uri("/v1/checkout/sessions")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(JsonNode.class);
            return new GatewayLink(response.path("id").asText(), response.path("url").asText());
        } catch (RestClientException e) {
            throw new GatewayException("Stripe checkout session could not be created", e);
        }
    }

    @Override
    public WebhookOutcome parseWebhook(Map<String, String> headers, String body) {
        verifySignature(headers.get("stripe-signature"), body);
        JsonNode root;
        try {
            root = objectMapper.readTree(body);
        } catch (Exception e) {
            throw new InvalidWebhookException("Malformed webhook body");
        }
        JsonNode session = root.path("data").path("object");
        String reference = session.path("id").asText(null);
        return switch (root.path("type").asText()) {
            case "checkout.session.completed", "checkout.session.async_payment_succeeded" ->
                    "paid".equals(session.path("payment_status").asText())
                            ? new WebhookOutcome(reference, PaymentStatus.SUCCEEDED, null) : null;
            case "checkout.session.async_payment_failed" ->
                    new WebhookOutcome(reference, PaymentStatus.FAILED, "Payment failed");
            case "checkout.session.expired" -> new WebhookOutcome(reference, PaymentStatus.FAILED, "Checkout expired");
            default -> null;
        };
    }

    private void verifySignature(String header, String body) {
        if (header == null) {
            throw new InvalidWebhookException("Missing Stripe-Signature header");
        }
        String timestamp = null;
        String[] parts = header.split(",");
        for (String part : parts) {
            if (part.startsWith("t=")) {
                timestamp = part.substring(2);
            }
        }
        if (timestamp == null) {
            throw new InvalidWebhookException("Invalid Stripe-Signature header");
        }
        long age = clock.instant().getEpochSecond() - Long.parseLong(timestamp);
        if (Math.abs(age) > properties.stripe().webhookToleranceSeconds()) {
            throw new InvalidWebhookException("Stripe webhook timestamp outside tolerance");
        }
        String expected = Hmac.sha256Hex(properties.stripe().webhookSecret() == null ? "" : properties.stripe().webhookSecret(),
                timestamp + "." + body);
        boolean valid = Arrays.stream(parts)
                .filter(p -> p.startsWith("v1="))
                .anyMatch(p -> Hmac.matches(expected, p.substring(3)));
        if (!valid) {
            throw new InvalidWebhookException("Invalid Stripe signature");
        }
    }
}
