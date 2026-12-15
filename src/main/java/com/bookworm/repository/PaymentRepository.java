package com.bookworm.repository;

import com.bookworm.domain.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {
    Optional<Payment> findByIdAndOrderId(UUID id, UUID orderId);

    Optional<Payment> findByOrderIdAndIdempotencyKey(UUID orderId, String idempotencyKey);
}
