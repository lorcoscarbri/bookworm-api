package com.bookworm.web;

import com.bookworm.dto.Api;
import com.bookworm.security.CurrentMember;
import com.bookworm.service.PaymentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService payments;

    @GetMapping("/payment-methods")
    public Api.Items<Api.PaymentMethodInfo> methods() {
        return new Api.Items<>(payments.methods());
    }

    @PostMapping("/orders/{orderId}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public Api.PaymentConfirmation pay(@PathVariable String orderId,
                                       @RequestHeader("Idempotency-Key") String idempotencyKey,
                                       @Valid @RequestBody Api.PaymentRequest request) {
        return payments.pay(CurrentMember.id(), orderId, idempotencyKey, request);
    }

    @GetMapping("/orders/{orderId}/payments/{paymentId}")
    public Api.Payment get(@PathVariable String orderId, @PathVariable String paymentId) {
        return payments.get(CurrentMember.id(), orderId, paymentId);
    }
}
