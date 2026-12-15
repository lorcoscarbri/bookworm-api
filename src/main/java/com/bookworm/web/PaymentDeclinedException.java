package com.bookworm.web;

import org.springframework.http.HttpStatus;

import java.util.List;

public class PaymentDeclinedException extends ApiException {

    public PaymentDeclinedException(String reason) {
        super(HttpStatus.PAYMENT_REQUIRED, "PAYMENT_DECLINED", "Pagamento recusado", reason, List.of());
    }
}
