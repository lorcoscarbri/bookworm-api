package com.bookworm.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
public class Order {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    private BigDecimal itemsTotal;
    private BigDecimal tax;
    private BigDecimal deliveryCharges;
    private String couponCode;
    private BigDecimal couponDiscount;
    private int giftPointsRedeemed;
    private BigDecimal giftPointsDiscount;
    private BigDecimal grandTotal;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "shipping_address_id")
    private Address shippingAddress;

    private Instant createdAt;
    private Instant cancellableUntil;
    private Instant cancelledAt;
    private String cancelReason;
    private LocalDate estimatedDeliveryDate;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order")
    @OrderBy("createdAt desc")
    private List<Payment> payments = new ArrayList<>();

    public boolean isCancellable(Instant now) {
        return (status == OrderStatus.PENDING_PAYMENT || status == OrderStatus.CONFIRMED)
                && now.isBefore(cancellableUntil);
    }
}
