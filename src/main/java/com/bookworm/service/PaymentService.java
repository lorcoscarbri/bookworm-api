package com.bookworm.service;

import com.bookworm.domain.Order;
import com.bookworm.domain.OrderStatus;
import com.bookworm.domain.Payment;
import com.bookworm.domain.PaymentMethodCode;
import com.bookworm.domain.PaymentStatus;
import com.bookworm.dto.Api;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.PaymentRepository;
import com.bookworm.web.ApiException;
import com.bookworm.web.PaymentDeclinedException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/** Processa pagamentos em um gateway simulado. */
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final Pattern CARD = Pattern.compile("^[0-9]{13,19}$");
    private static final Pattern CVV = Pattern.compile("^[0-9]{3,4}$");
    private static final Pattern EXPIRY = Pattern.compile("^(0[1-9]|1[0-2])/([0-9]{4})$");
    private static final Pattern UPI = Pattern.compile("^[A-Za-z0-9._-]{2,}@[A-Za-z0-9]{2,}$");

    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final Mapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<Api.PaymentMethodInfo> methods() {
        return List.of(
                new Api.PaymentMethodInfo(PaymentMethodCode.CREDIT_CARD, "Cartão de crédito", true),
                new Api.PaymentMethodInfo(PaymentMethodCode.DEBIT_CARD, "Cartão de débito", true),
                new Api.PaymentMethodInfo(PaymentMethodCode.UPI, "UPI", true),
                new Api.PaymentMethodInfo(PaymentMethodCode.WALLET, "Carteira", true));
    }

    /** Pagamento recusado grava a tentativa (FAILED) e ainda assim responde 402. */
    @Transactional(noRollbackFor = PaymentDeclinedException.class)
    public Api.PaymentConfirmation pay(UUID memberId, String orderId, String idempotencyKey,
                                       Api.PaymentRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100) {
            throw ApiException.validation(List.of(
                    new ApiException.FieldError("Idempotency-Key", "Informe uma chave de até 100 caracteres")));
        }
        Order order = orders.findWithLockByIdAndMemberId(Ids.parse(orderId, "ORDER_NOT_FOUND"), memberId)
                .orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "Pedido não encontrado."));

        // reenvio com a mesma chave devolve o resultado anterior sem cobrar de novo
        Payment previous = payments.findByOrderIdAndIdempotencyKey(order.getId(), idempotencyKey).orElse(null);
        if (previous != null) {
            if (previous.getStatus() == PaymentStatus.FAILED) {
                throw new PaymentDeclinedException(previous.getFailureReason());
            }
            return new Api.PaymentConfirmation(mapper.payment(previous), mapper.order(order));
        }
        if (order.getStatus() != OrderStatus.PENDING_PAYMENT) {
            throw ApiException.conflict("ORDER_NOT_PAYABLE", "Pedido não pode ser pago",
                    "O pedido está com status " + order.getStatus() + ".");
        }

        String masked = validate(request);
        String decline = gatewayDecline(request);

        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setOrder(order);
        payment.setMethod(request.method());
        payment.setAmount(order.getGrandTotal());
        payment.setMaskedInstrument(masked);
        payment.setIdempotencyKey(idempotencyKey);
        payment.setCreatedAt(Instant.now(clock));
        payment.setGatewayTransactionId("txn_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16));

        if (decline != null) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(decline);
            payments.save(payment);
            throw new PaymentDeclinedException(decline);
        }
        payment.setStatus(PaymentStatus.SUCCEEDED);
        payments.save(payment);
        order.getPayments().add(0, payment);
        order.setStatus(OrderStatus.CONFIRMED);
        return new Api.PaymentConfirmation(mapper.payment(payment), mapper.order(order));
    }

    @Transactional(readOnly = true)
    public Api.Payment get(UUID memberId, String orderId, String paymentId) {
        Order order = orders.findByIdAndMemberId(Ids.parse(orderId, "ORDER_NOT_FOUND"), memberId)
                .orElseThrow(() -> ApiException.notFound("ORDER_NOT_FOUND", "Pedido não encontrado."));
        return payments.findByIdAndOrderId(Ids.parse(paymentId, "PAYMENT_NOT_FOUND"), order.getId())
                .map(mapper::payment)
                .orElseThrow(() -> ApiException.notFound("PAYMENT_NOT_FOUND", "Pagamento não encontrado."));
    }

    /** Valida os dados conforme o método e devolve o instrumento mascarado. */
    private String validate(Api.PaymentRequest r) {
        List<ApiException.FieldError> errors = new java.util.ArrayList<>();
        String masked = null;
        switch (r.method()) {
            case CREDIT_CARD, DEBIT_CARD -> {
                if (r.cardNumber() == null || !CARD.matcher(r.cardNumber()).matches()) {
                    errors.add(new ApiException.FieldError("cardNumber", "Deve conter de 13 a 19 dígitos"));
                }
                if (r.nameOnCard() == null || r.nameOnCard().isBlank()) {
                    errors.add(new ApiException.FieldError("nameOnCard", "Campo obrigatório"));
                }
                if (r.cvv() == null || !CVV.matcher(r.cvv()).matches()) {
                    errors.add(new ApiException.FieldError("cvv", "Deve conter 3 ou 4 dígitos"));
                }
                var m = r.expiry() == null ? null : EXPIRY.matcher(r.expiry());
                if (m == null || !m.matches()) {
                    errors.add(new ApiException.FieldError("expiry", "Formato esperado: MM/YYYY"));
                } else if (YearMonth.of(Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)))
                        .isBefore(YearMonth.now(clock.withZone(ZoneOffset.UTC)))) {
                    errors.add(new ApiException.FieldError("expiry", "Cartão expirado"));
                }
                if (errors.isEmpty()) {
                    masked = "**** **** **** " + r.cardNumber().substring(r.cardNumber().length() - 4);
                }
            }
            case UPI -> {
                if (r.upiId() == null || !UPI.matcher(r.upiId()).matches()) {
                    errors.add(new ApiException.FieldError("upiId", "UPI ID inválido"));
                } else {
                    masked = r.upiId();
                }
            }
            case WALLET -> masked = "Carteira Book Worm";
        }
        if (!errors.isEmpty()) {
            throw ApiException.validation(errors);
        }
        return masked;
    }

    /** Regras do gateway simulado: cartões terminados em 0002 e UPI IDs "fail*" são recusados. */
    private String gatewayDecline(Api.PaymentRequest r) {
        return switch (r.method()) {
            case CREDIT_CARD, DEBIT_CARD -> r.cardNumber().endsWith("0002") ? "Cartão recusado pelo emissor." : null;
            case UPI -> r.upiId().toLowerCase().startsWith("fail") ? "Transação UPI recusada." : null;
            case WALLET -> null;
        };
    }
}
