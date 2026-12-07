package com.ecommerce.paymentservice.gateways;

import com.ecommerce.paymentservice.config.PaymentProperties;
import com.ecommerce.paymentservice.exceptions.GatewayException;
import com.ecommerce.paymentservice.exceptions.InvalidWebhookException;
import com.ecommerce.paymentservice.models.Payment;
import com.ecommerce.paymentservice.models.PaymentStatus;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Razorpay Payment Links (https://razorpay.com/docs/api/payments/payment-links/).
 * Webhooks are signed with HMAC-SHA256 of the raw body in the X-Razorpay-Signature header.
 */
@Component
public class RazorpayPaymentGateway implements PaymentGateway {

    public static final String NAME = "razorpay";

    private final PaymentProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public RazorpayPaymentGateway(PaymentProperties properties, RestClient.Builder builder, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        PaymentProperties.Razorpay config = properties.razorpay();
        this.restClient = builder.clone()
                .baseUrl(config.baseUrl())
                .defaultHeaders(h -> h.setBasicAuth(nullToEmpty(config.keyId()), nullToEmpty(config.keySecret())))
                .build();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public GatewayLink createLink(Payment payment, String customerEmail, String customerName) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("amount", toMinorUnits(payment.getAmount())); // paise
        body.put("currency", payment.getCurrency());
        body.put("reference_id", "order_" + payment.getOrderId());
        body.put("description", "Order #" + payment.getOrderId());
        body.put("customer", Map.of("email", customerEmail, "name", customerName == null ? "" : customerName));
        body.put("notify", Map.of("email", true));
        body.put("callback_url", properties.callbackUrl());
        body.put("callback_method", "get");
        try {
            JsonNode response = restClient.post().uri("/v1/payment_links").body(body).retrieve().body(JsonNode.class);
            return new GatewayLink(response.path("id").asText(), response.path("short_url").asText());
        } catch (RestClientException e) {
            throw new GatewayException("Razorpay payment link could not be created", e);
        }
    }

    @Override
    public WebhookOutcome parseWebhook(Map<String, String> headers, String body) {
        String expected = Hmac.sha256Hex(nullToEmpty(properties.razorpay().webhookSecret()), body);
        if (!Hmac.matches(expected, headers.get("x-razorpay-signature"))) {
            throw new InvalidWebhookException("Invalid Razorpay signature");
        }
        JsonNode root = read(body);
        String reference = root.path("payload").path("payment_link").path("entity").path("id").asText(null);
        return switch (root.path("event").asText()) {
            case "payment_link.paid" -> new WebhookOutcome(reference, PaymentStatus.SUCCEEDED, null);
            case "payment_link.expired" -> new WebhookOutcome(reference, PaymentStatus.FAILED, "Payment link expired");
            case "payment_link.cancelled" -> new WebhookOutcome(reference, PaymentStatus.FAILED, "Payment link cancelled");
            default -> null;
        };
    }

    static long toMinorUnits(BigDecimal amount) {
        return amount.movePointRight(2).longValueExact();
    }

    private JsonNode read(String body) {
        try {
            return objectMapper.readTree(body);
        } catch (Exception e) {
            throw new InvalidWebhookException("Malformed webhook body");
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
