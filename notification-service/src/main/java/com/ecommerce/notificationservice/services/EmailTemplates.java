package com.ecommerce.notificationservice.services;

import com.ecommerce.notificationservice.events.OrderEvent;
import com.ecommerce.notificationservice.events.UserEvent;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.stream.Collectors;

/** Plain-text emails. Returns empty for event types that should not notify anyone. */
@Component
public class EmailTemplates {

    public Optional<EmailMessage> forUserEvent(UserEvent event) {
        if (!"USER_REGISTERED".equals(event.type())) {
            return Optional.empty();
        }
        return Optional.of(new EmailMessage(event.email(), "Welcome to the store, " + event.name() + "!",
                """
                Hi %s,

                Your account has been created. You can now browse the catalogue, add items to your cart and check out.

                Happy shopping!
                """.formatted(event.name())));
    }

    public Optional<EmailMessage> forOrderEvent(OrderEvent event) {
        return switch (event.type()) {
            case "ORDER_PLACED" -> Optional.of(new EmailMessage(event.userEmail(),
                    "Order #" + event.orderId() + " received",
                    """
                    We have received your order #%d and reserved your items.

                    %s
                    Total: %s %s

                    Complete the payment within 30 minutes to confirm the order.
                    """.formatted(event.orderId(), lines(event), event.currency(), money(event.totalAmount()))));
            case "ORDER_CONFIRMED" -> Optional.of(new EmailMessage(event.userEmail(),
                    "Order #" + event.orderId() + " confirmed",
                    """
                    Payment received - your order #%d is confirmed.

                    %s
                    Total paid: %s %s
                    """.formatted(event.orderId(), lines(event), event.currency(), money(event.totalAmount()))));
            case "ORDER_CANCELLED" -> Optional.of(new EmailMessage(event.userEmail(),
                    "Order #" + event.orderId() + " cancelled",
                    """
                    Your order #%d has been cancelled.
                    Reason: %s

                    No payment has been taken for this order.
                    """.formatted(event.orderId(), event.reason() == null ? "not given" : event.reason())));
            default -> Optional.empty();
        };
    }

    private static String lines(OrderEvent event) {
        if (event.items() == null) {
            return "";
        }
        return event.items().stream()
                .map(i -> "  %d x %s @ %s".formatted(i.quantity(), i.title(), money(i.unitPrice())))
                .collect(Collectors.joining("\n")) + "\n";
    }

    private static String money(BigDecimal amount) {
        return amount == null ? "-" : amount.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
