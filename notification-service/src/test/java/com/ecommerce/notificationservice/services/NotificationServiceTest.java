package com.ecommerce.notificationservice.services;

import com.ecommerce.notificationservice.events.OrderEvent;
import com.ecommerce.notificationservice.events.UserEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private EmailSender sender;
    @Mock
    private DeduplicationService dedup;

    private NotificationService service() {
        return new NotificationService(new EmailTemplates(), sender, dedup);
    }

    @Test
    void orderConfirmedSendsEmailWithLines() {
        when(dedup.firstTime("order:evt-1")).thenReturn(true);
        service().onOrderEvent(new OrderEvent("evt-1", "ORDER_CONFIRMED", 12L, "asha@example.com",
                new BigDecimal("2097"), "INR",
                List.of(new OrderEvent.Item("Clean Code", 2, new BigDecimal("599"))), null));

        ArgumentCaptor<EmailMessage> mail = ArgumentCaptor.forClass(EmailMessage.class);
        verify(sender).send(mail.capture());
        assertThat(mail.getValue().to()).isEqualTo("asha@example.com");
        assertThat(mail.getValue().subject()).isEqualTo("Order #12 confirmed");
        assertThat(mail.getValue().body()).contains("2 x Clean Code @ 599.00", "INR 2097.00");
    }

    @Test
    void duplicateEventSendsNothing() {
        when(dedup.firstTime(anyString())).thenReturn(false);
        service().onUserEvent(new UserEvent("USER_REGISTERED", 1L, "a@b.com", "A"));
        verify(sender, never()).send(any());
    }

    @Test
    void failedSendIsForgottenSoRetryCanSucceed() {
        when(dedup.firstTime("user:USER_REGISTERED:1")).thenReturn(true);
        doThrow(new RuntimeException("SMTP down")).when(sender).send(any());

        assertThatThrownBy(() -> service().onUserEvent(new UserEvent("USER_REGISTERED", 1L, "a@b.com", "A")))
                .hasMessage("SMTP down");
        verify(dedup).forget("user:USER_REGISTERED:1");
    }

    @Test
    void unknownEventTypesAreIgnored() {
        service().onOrderEvent(new OrderEvent("evt-9", "SOMETHING_ELSE", 1L, "a@b.com", null, "INR", null, null));
        verify(sender, never()).send(any());
        verify(dedup, never()).firstTime(anyString());
    }
}
