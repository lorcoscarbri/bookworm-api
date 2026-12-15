package com.bookworm.service;

import com.bookworm.config.BookwormProperties;
import com.bookworm.domain.Address;
import com.bookworm.domain.Brand;
import com.bookworm.domain.Category;
import com.bookworm.domain.Member;
import com.bookworm.domain.Order;
import com.bookworm.domain.OrderItem;
import com.bookworm.domain.Payment;
import com.bookworm.domain.Product;
import com.bookworm.dto.Api;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** Converte entidades em DTOs. Deve ser chamado dentro de uma transação (associações lazy). */
@Component
public class Mapper {

    private final BookwormProperties props;
    private final DeliveryEstimator estimator;
    private final Clock clock;

    public Mapper(BookwormProperties props, DeliveryEstimator estimator, Clock clock) {
        this.props = props;
        this.estimator = estimator;
        this.clock = clock;
    }

    public Api.Money money(BigDecimal amount) {
        return new Api.Money(amount.setScale(2, RoundingMode.HALF_UP), props.currency());
    }

    public Api.Member member(Member m) {
        return new Api.Member(m.getId().toString(), m.getName(), m.getEmail(), m.getRole().name(),
                m.entitlementList());
    }

    public Api.Category category(Category c) {
        return new Api.Category(c.getId().toString(), c.getName(), c.getSlug());
    }

    public Api.Brand brand(Brand b) {
        return b == null ? null : new Api.Brand(b.getId().toString(), b.getName());
    }

    private List<Api.Author> authors(Product p) {
        return p.getAuthors().stream().map(a -> new Api.Author(a.getId().toString(), a.getName()))
                .sorted(Comparator.comparing(Api.Author::name)).toList();
    }

    private List<Api.Category> categories(Product p) {
        return p.getCategories().stream().map(this::category).sorted(Comparator.comparing(Api.Category::name))
                .toList();
    }

    public Api.ProductSummary productSummary(Product p) {
        return productSummary(p, null);
    }

    public Api.ProductSummary productSummary(Product p, String postalCode) {
        return new Api.ProductSummary(p.getId().toString(), p.getTitle(), authors(p), brand(p.getBrand()),
                categories(p), p.getShortDescription(), p.getFormat(), p.getLanguage(), money(p.getPrice()),
                p.getCoverImageUrl(), p.isAvailable(), estimator.estimate(p, postalCode));
    }

    public Api.ProductDetail productDetail(Product p, String postalCode) {
        Api.ProductSummary s = productSummary(p, postalCode);
        return new Api.ProductDetail(s.id(), s.title(), s.authors(), s.brand(), s.categories(),
                s.shortDescription(), s.format(), s.language(), s.price(), s.coverImageUrl(), s.available(),
                s.estimatedDeliveryDate(), p.getDescription(), p.getIsbn(), p.getAverageRating(),
                p.getCopiesSold(), p.getStockQuantity());
    }

    public Api.Address address(Address a) {
        return new Api.Address(a.getId().toString(), a.getFirstName(), a.getLastName(), a.getEmail(),
                a.getLine1(), a.getLine2(), a.getCity(), a.getState(), a.getPostalCode(), a.getCountry(),
                a.getPhone(), a.isDefaultAddress());
    }

    public Api.Payment payment(Payment p) {
        return new Api.Payment(p.getId().toString(), p.getOrder().getId().toString(), p.getMethod(),
                p.getStatus(), money(p.getAmount()), p.getMaskedInstrument(), p.getGatewayTransactionId(),
                p.getFailureReason(), p.getCreatedAt(), p.getRefundedAt());
    }

    public Api.OrderTotals totals(Order o) {
        return new Api.OrderTotals(money(o.getItemsTotal()), money(o.getTax()), money(o.getDeliveryCharges()),
                money(o.getCouponDiscount()), money(o.getGiftPointsDiscount()),
                money(o.getCouponDiscount().add(o.getGiftPointsDiscount())), money(o.getGrandTotal()));
    }

    private Api.OrderItem orderItem(OrderItem i) {
        return new Api.OrderItem(productSummary(i.getProduct()), i.getQuantity(), money(i.getUnitPrice()),
                money(i.getSubtotal()), i.getEstimatedDeliveryDate());
    }

    public Api.Order order(Order o) {
        Instant now = Instant.now(clock);
        Payment latest = o.getPayments().isEmpty() ? null : o.getPayments().get(0);
        return new Api.Order(o.getId().toString(), o.getStatus(),
                o.getItems().stream().map(this::orderItem).toList(), totals(o), address(o.getShippingAddress()),
                o.getCouponCode(), o.getGiftPointsRedeemed(), o.getCreatedAt(), o.getCancellableUntil(),
                o.isCancellable(now), o.getCancelledAt(), o.getEstimatedDeliveryDate(),
                latest == null ? null : payment(latest));
    }
}
