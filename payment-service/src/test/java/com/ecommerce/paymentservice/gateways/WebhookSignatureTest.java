package com.ecommerce.paymentservice.gateways;

import com.ecommerce.paymentservice.config.PaymentProperties;
import com.ecommerce.paymentservice.exceptions.InvalidWebhookException;
import com.ecommerce.paymentservice.models.PaymentStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebhookSignatureTest {

    private static final Instant NOW = Instant.parse("2026-12-07T10:00:00Z");
    private static final PaymentProperties PROPS = new PaymentProperties("mock", "http://localhost:8080",
            "http://localhost:3000/orders",
            new PaymentProperties.Razorpay("http://localhost:0", "key", "secret", "rzp_secret"),
            new PaymentProperties.Stripe("http://localhost:0", "sk_test", "whsec_test", 300));

    private final RazorpayPaymentGateway razorpay =
            new RazorpayPaymentGateway(PROPS, RestClient.builder(), new ObjectMapper());
    private final StripePaymentGateway stripe = new StripePaymentGateway(PROPS, RestClient.builder(),
            new ObjectMapper(), Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void razorpayPaidEventWithValidSignatureSucceeds() {
        String body = """
                {"event":"payment_link.paid","payload":{"payment_link":{"entity":{"id":"plink_123"}}}}""";
        var outcome = razorpay.parseWebhook(
                Map.of("x-razorpay-signature", Hmac.sha256Hex("rzp_secret", body)), body);

        assertThat(outcome.reference()).isEqualTo("plink_123");
        assertThat(outcome.status()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    void razorpayRejectsTamperedBody() {
        String body = "{\"event\":\"payment_link.paid\"}";
        String signature = Hmac.sha256Hex("rzp_secret", body);

        assertThatThrownBy(() -> razorpay.parseWebhook(Map.of("x-razorpay-signature", signature),
                body.replace("paid", "expired")))
                .isInstanceOf(InvalidWebhookException.class);
    }

    @Test
    void razorpayIgnoresUnrelatedEvents() {
        String body = "{\"event\":\"refund.created\"}";
        assertThat(razorpay.parseWebhook(Map.of("x-razorpay-signature", Hmac.sha256Hex("rzp_secret", body)), body))
                .isNull();
    }

    @Test
    void stripeCompletedSessionWithValidSignatureSucceeds() {
        String body = """
                {"type":"checkout.session.completed","data":{"object":{"id":"cs_test_1","payment_status":"paid"}}}""";
        long t = NOW.getEpochSecond();
        String header = "t=" + t + ",v1=" + Hmac.sha256Hex("whsec_test", t + "." + body);

        var outcome = stripe.parseWebhook(Map.of("stripe-signature", header), body);

        assertThat(outcome.reference()).isEqualTo("cs_test_1");
        assertThat(outcome.status()).isEqualTo(PaymentStatus.SUCCEEDED);
    }

    @Test
    void stripeRejectsReplayedOldWebhook() {
        String body = "{\"type\":\"checkout.session.completed\"}";
        long t = NOW.minusSeconds(3600).getEpochSecond();
        String header = "t=" + t + ",v1=" + Hmac.sha256Hex("whsec_test", t + "." + body);

        assertThatThrownBy(() -> stripe.parseWebhook(Map.of("stripe-signature", header), body))
                .isInstanceOf(InvalidWebhookException.class)
                .hasMessageContaining("tolerance");
    }

    @Test
    void amountsAreSentInMinorUnits() {
        assertThat(RazorpayPaymentGateway.toMinorUnits(new java.math.BigDecimal("2097.50"))).isEqualTo(209750L);
    }
}
