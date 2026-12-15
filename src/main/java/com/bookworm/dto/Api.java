package com.bookworm.dto;

import com.bookworm.domain.OrderStatus;
import com.bookworm.domain.PaymentMethodCode;
import com.bookworm.domain.PaymentStatus;
import com.bookworm.domain.ProductFormat;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Contratos da API, espelhando os schemas de openapi.yaml. */
public final class Api {

    private Api() {
    }

    // ------------------------------------------------------------ Comuns
    public record Money(BigDecimal amount, String currency) {
    }

    public record PageMeta(int page, int size, long totalElements, int totalPages) {
    }

    public record Items<T>(List<T> items) {
    }

    // ------------------------------------------------------------ Member
    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password) {
    }

    public record RegisterRequest(@NotBlank @Size(max = 120) String name,
                                  @NotBlank @Email @Size(max = 160) String email,
                                  @NotBlank @Size(min = 8, max = 72) String password) {
    }

    public record Member(String id, String name, String email, String role, List<String> entitlements) {
    }

    public record AuthToken(String accessToken, String tokenType, long expiresIn, Member member) {
    }

    public record GiftPointsBalance(int balance, Money pointValue) {
    }

    // ----------------------------------------------------------- Catalog
    public record Category(String id, String name, String slug) {
    }

    public record Brand(String id, String name) {
    }

    public record Author(String id, String name) {
    }

    public record ProductSummary(String id, String title, List<Author> authors, Brand brand,
                                 List<Category> categories, String shortDescription, ProductFormat format,
                                 String language, Money price, String coverImageUrl, boolean available,
                                 LocalDate estimatedDeliveryDate) {
    }

    public record ProductDetail(String id, String title, List<Author> authors, Brand brand,
                                List<Category> categories, String shortDescription, ProductFormat format,
                                String language, Money price, String coverImageUrl, boolean available,
                                LocalDate estimatedDeliveryDate, String description, String isbn,
                                BigDecimal averageRating, long copiesSold, int stockQuantity) {
    }

    public record ProductSummaryList(List<ProductSummary> items) {
    }

    public record ProductPage(List<ProductSummary> items, PageMeta page) {
    }

    public record RelatedProducts(List<ProductSummary> upSell, List<ProductSummary> crossSell) {
    }

    public record HomePage(List<Category> categories, List<ProductSummary> recommended,
                           List<ProductSummary> bestsellers, List<ProductSummary> newLaunches) {
    }

    // -------------------------------------------------------------- Cart
    public record AddCartItemRequest(@NotBlank String productId, @Min(1) Integer quantity) {
    }

    public record UpdateCartItemRequest(@NotNull @Min(1) Integer quantity) {
    }

    public record CartItem(String id, ProductSummary product, int quantity, Money unitPrice, Money subtotal) {
    }

    public record Cart(List<CartItem> items, int itemCount, Money subtotal) {
    }

    // --------------------------------------------------------- Addresses
    public record AddressInput(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @Email @Size(max = 160) String email,
            @NotBlank @Size(max = 200) String line1,
            @Size(max = 200) String line2,
            @NotBlank @Size(max = 100) String city,
            @NotBlank @Size(max = 100) String state,
            @NotBlank @Size(max = 20) String postalCode,
            @NotBlank @jakarta.validation.constraints.Pattern(regexp = "^[A-Za-z]{2}$",
                    message = "deve ser um código ISO 3166-1 alpha-2") String country,
            @NotBlank @Size(max = 30) String phone,
            Boolean isDefault) {
    }

    public record Address(String id, String firstName, String lastName, String email, String line1, String line2,
                          String city, String state, String postalCode, String country, String phone,
                          boolean isDefault) {
    }

    // ---------------------------------------------------------- Checkout
    public record QuoteRequest(String shippingAddressId, @Size(max = 40) String couponCode,
                               @Min(0) Integer giftPointsToRedeem) {
    }

    public record CheckoutRequest(String shippingAddressId, @Valid AddressInput shippingAddress,
                                  Boolean saveAddress, @Size(max = 40) String couponCode,
                                  @Min(0) Integer giftPointsToRedeem) {
    }

    public record OrderTotals(Money itemsTotal, Money tax, Money deliveryCharges, Money couponDiscount,
                              Money giftPointsDiscount, Money discount, Money grandTotal) {
    }

    // ------------------------------------------------------------ Orders
    public record OrderItem(ProductSummary product, int quantity, Money unitPrice, Money subtotal,
                            LocalDate estimatedDeliveryDate) {
    }

    public record Order(String id, OrderStatus status, List<OrderItem> items, OrderTotals totals,
                        Address shippingAddress, String couponCode, int giftPointsRedeemed, Instant createdAt,
                        Instant cancellableUntil, boolean cancellable, Instant cancelledAt,
                        LocalDate estimatedDeliveryDate, Payment payment) {
    }

    public record OrderPage(List<Order> items, PageMeta page) {
    }

    public record CancelOrderRequest(@Size(max = 500) String reason) {
    }

    // ---------------------------------------------------------- Payments
    public record PaymentMethodInfo(PaymentMethodCode code, String name, boolean enabled) {
    }

    /** Campos conforme o método: cartão (cardNumber, nameOnCard, cvv, expiry), UPI (upiId) ou carteira. */
    public record PaymentRequest(@NotNull PaymentMethodCode method, String cardNumber, String nameOnCard,
                                 String cvv, String expiry, String upiId) {
    }

    public record Payment(String id, String orderId, PaymentMethodCode method, PaymentStatus status,
                          Money amount, String maskedInstrument, String gatewayTransactionId,
                          String failureReason, Instant createdAt, Instant refundedAt) {
    }

    public record PaymentConfirmation(Payment payment, Order order) {
    }
}
