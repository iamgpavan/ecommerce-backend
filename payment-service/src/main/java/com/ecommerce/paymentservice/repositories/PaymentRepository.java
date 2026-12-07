package com.ecommerce.paymentservice.repositories;

import com.ecommerce.paymentservice.models.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByOrderId(Long orderId);

    Optional<Payment> findByGatewayAndGatewayReference(String gateway, String gatewayReference);
}
