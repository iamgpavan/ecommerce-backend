package com.ecommerce.paymentservice.gateways;

import com.ecommerce.paymentservice.config.PaymentProperties;
import com.ecommerce.paymentservice.exceptions.InvalidWebhookException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class PaymentGatewayRegistry {

    private final Map<String, PaymentGateway> gateways;
    private final String activeGateway;

    public PaymentGatewayRegistry(List<PaymentGateway> gateways, PaymentProperties properties) {
        this.gateways = gateways.stream().collect(Collectors.toMap(PaymentGateway::name, Function.identity()));
        this.activeGateway = properties.gateway();
        if (!this.gateways.containsKey(activeGateway)) {
            throw new IllegalStateException("Unknown payment.gateway '" + activeGateway + "'; expected one of "
                    + this.gateways.keySet());
        }
    }

    /** Gateway used for new payments. */
    public PaymentGateway active() {
        return gateways.get(activeGateway);
    }

    /** Gateway named in a webhook URL; payments created before a switch still settle on their own gateway. */
    public PaymentGateway byName(String name) {
        PaymentGateway gateway = gateways.get(name);
        if (gateway == null) {
            throw new InvalidWebhookException("Unknown gateway: " + name);
        }
        return gateway;
    }
}
