package com.bookworm.web;

import com.bookworm.domain.OrderStatus;
import com.bookworm.dto.Api;
import com.bookworm.security.CurrentMember;
import com.bookworm.service.OrderService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orders;

    @PostMapping("/checkout/quote")
    public Api.OrderTotals quote(@Valid @RequestBody Api.QuoteRequest request) {
        return orders.quote(CurrentMember.id(), request);
    }

    @PostMapping("/orders")
    @ResponseStatus(HttpStatus.CREATED)
    public Api.Order create(@Valid @RequestBody Api.CheckoutRequest request) {
        return orders.create(CurrentMember.id(), request);
    }

    @GetMapping("/orders")
    public Api.OrderPage list(@RequestParam(required = false) OrderStatus status,
                              @RequestParam(defaultValue = "0") @Min(0) int page,
                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return orders.list(CurrentMember.id(), status, page, size);
    }

    @GetMapping("/orders/{orderId}")
    public Api.Order get(@PathVariable String orderId) {
        return orders.get(CurrentMember.id(), orderId);
    }

    @PostMapping("/orders/{orderId}/reorder")
    public Api.Cart reorder(@PathVariable String orderId) {
        return orders.reorder(CurrentMember.id(), orderId);
    }

    @PostMapping("/orders/{orderId}/cancel")
    public Api.Order cancel(@PathVariable String orderId,
                            @Valid @RequestBody(required = false) Api.CancelOrderRequest request) {
        return orders.cancel(CurrentMember.id(), orderId, request);
    }
}
