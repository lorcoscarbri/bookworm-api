package com.bookworm.service;

import com.bookworm.config.BookwormProperties;
import com.bookworm.domain.Address;
import com.bookworm.domain.CartItem;
import com.bookworm.domain.Coupon;
import com.bookworm.domain.Member;
import com.bookworm.domain.Order;
import com.bookworm.domain.OrderItem;
import com.bookworm.domain.OrderStatus;
import com.bookworm.domain.Payment;
import com.bookworm.domain.PaymentStatus;
import com.bookworm.domain.Product;
import com.bookworm.domain.ProductFormat;
import com.bookworm.dto.Api;
import com.bookworm.repository.AddressRepository;
import com.bookworm.repository.CartItemRepository;
import com.bookworm.repository.CouponRepository;
import com.bookworm.repository.MemberRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.ProductRepository;
import com.bookworm.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional
public class OrderService {

    static final Duration CANCEL_WINDOW = Duration.ofHours(48);

    private final OrderRepository orders;
    private final CartItemRepository cartItems;
    private final AddressRepository addresses;
    private final MemberRepository members;
    private final ProductRepository products;
    private final CouponRepository coupons;
    private final AddressService addressService;
    private final CartService cartService;
    private final DeliveryEstimator estimator;
    private final BookwormProperties props;
    private final Mapper mapper;
    private final Clock clock;

    /** Valores calculados do checkout. */
    private record Pricing(BigDecimal itemsTotal, BigDecimal tax, BigDecimal delivery, BigDecimal couponDiscount,
                           BigDecimal pointsDiscount, BigDecimal grandTotal, String couponCode, int points) {
    }

    // ----------------------------------------------------------- Quote
    @Transactional(readOnly = true)
    public Api.OrderTotals quote(UUID memberId, Api.QuoteRequest request) {
        Member member = members.findById(memberId)
                .orElseThrow(() -> ApiException.unauthorized("Membro não encontrado."));
        if (request.shippingAddressId() != null) {
            findAddress(memberId, request.shippingAddressId());
        }
        List<CartItem> items = cartItems.findByMemberIdOrderByCreatedAtAsc(memberId);
        return toTotals(price(member, items, request.couponCode(), request.giftPointsToRedeem()));
    }

    // ---------------------------------------------------------- Create
    public Api.Order create(UUID memberId, Api.CheckoutRequest request) {
        boolean hasId = request.shippingAddressId() != null;
        boolean hasAddress = request.shippingAddress() != null;
        if (hasId == hasAddress) {
            throw ApiException.validation(List.of(new ApiException.FieldError("shippingAddressId",
                    "Informe shippingAddressId ou shippingAddress (apenas um)")));
        }

        // bloqueia membro (pontos/carrinho) e produtos (estoque) em ordem determinística
        Member member = members.findByIdForUpdate(memberId)
                .orElseThrow(() -> ApiException.unauthorized("Membro não encontrado."));
        List<CartItem> cart = cartItems.findByMemberIdOrderByCreatedAtAsc(memberId);
        Map<UUID, Product> locked = products.lockAllById(cart.stream().map(i -> i.getProduct().getId()).toList())
                .stream().collect(Collectors.toMap(Product::getId, p -> p));

        Address address = hasId
                ? findAddress(memberId, request.shippingAddressId())
                : addressService.persist(member, request.shippingAddress(), Boolean.TRUE.equals(request.saveAddress()),
                        Boolean.TRUE.equals(request.shippingAddress().isDefault()));

        Pricing pricing = price(member, cart, request.couponCode(), request.giftPointsToRedeem());
        Instant now = Instant.now(clock);

        Order order = new Order();
        order.setId(UUID.randomUUID());
        order.setMember(member);
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setItemsTotal(pricing.itemsTotal());
        order.setTax(pricing.tax());
        order.setDeliveryCharges(pricing.delivery());
        order.setCouponCode(pricing.couponCode());
        order.setCouponDiscount(pricing.couponDiscount());
        order.setGiftPointsRedeemed(pricing.points());
        order.setGiftPointsDiscount(pricing.pointsDiscount());
        order.setGrandTotal(pricing.grandTotal());
        order.setShippingAddress(address);
        order.setCreatedAt(now);
        order.setCancellableUntil(now.plus(CANCEL_WINDOW));

        LocalDate latest = null;
        for (CartItem ci : cart) {
            Product product = locked.get(ci.getProduct().getId());
            if (ci.getQuantity() > product.getStockQuantity()) {
                throw ApiException.conflict("OUT_OF_STOCK", "Produto sem estoque suficiente",
                        "Estoque disponível de \"" + product.getTitle() + "\": " + product.getStockQuantity() + ".");
            }
            product.setStockQuantity(product.getStockQuantity() - ci.getQuantity());
            product.setCopiesSold(product.getCopiesSold() + ci.getQuantity());

            OrderItem oi = new OrderItem();
            oi.setId(UUID.randomUUID());
            oi.setOrder(order);
            oi.setProduct(product);
            oi.setQuantity(ci.getQuantity());
            oi.setUnitPrice(product.getPrice());
            oi.setSubtotal(product.getPrice().multiply(BigDecimal.valueOf(ci.getQuantity())));
            oi.setEstimatedDeliveryDate(estimator.estimate(product, address.getPostalCode()));
            order.getItems().add(oi);
            if (latest == null || oi.getEstimatedDeliveryDate().isAfter(latest)) {
                latest = oi.getEstimatedDeliveryDate();
            }
        }
        order.setEstimatedDeliveryDate(latest);

        member.setGiftPoints(member.getGiftPoints() - pricing.points());
        orders.save(order);
        cartItems.deleteByMemberId(memberId);
        return mapper.order(order);
    }

    // ------------------------------------------------------------ Read
    @Transactional(readOnly = true)
    public Api.OrderPage list(UUID memberId, OrderStatus status, int page, int size) {
        PageRequest pr = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<Order> result = status == null ? orders.findByMemberId(memberId, pr)
                : orders.findByMemberIdAndStatus(memberId, status, pr);
        return new Api.OrderPage(result.getContent().stream().map(mapper::order).toList(),
                new Api.PageMeta(result.getNumber(), result.getSize(), result.getTotalElements(),
                        result.getTotalPages()));
    }

    @Transactional(readOnly = true)
    public Api.Order get(UUID memberId, String orderId) {
        return mapper.order(orders.findByIdAndMemberId(Ids.parse(orderId, "ORDER_NOT_FOUND"), memberId)
                .orElseThrow(OrderService::notFound));
    }

    // --------------------------------------------------------- Reorder
    public Api.Cart reorder(UUID memberId, String orderId) {
        Order order = orders.findByIdAndMemberId(Ids.parse(orderId, "ORDER_NOT_FOUND"), memberId)
                .orElseThrow(OrderService::notFound);
        Member member = members.findByIdForUpdate(memberId)
                .orElseThrow(() -> ApiException.unauthorized("Membro não encontrado."));

        boolean added = false;
        for (OrderItem oi : order.getItems()) {
            Product p = oi.getProduct();
            CartItem existing = cartItems.findByMemberIdAndProductId(memberId, p.getId()).orElse(null);
            int inCart = existing == null ? 0 : existing.getQuantity();
            int quantity = Math.min(oi.getQuantity(), p.getStockQuantity() - inCart);
            if (quantity <= 0) {
                continue; // indisponível: ignora o item
            }
            CartItem ci = existing;
            if (ci == null) {
                ci = new CartItem();
                ci.setId(UUID.randomUUID());
                ci.setMember(member);
                ci.setProduct(p);
                ci.setCreatedAt(Instant.now(clock));
            }
            ci.setQuantity(inCart + quantity);
            cartItems.save(ci);
            added = true;
        }
        if (!added) {
            throw ApiException.conflict("REORDER_UNAVAILABLE", "Itens indisponíveis",
                    "Nenhum item deste pedido está disponível para recompra.");
        }
        return cartService.get(memberId);
    }

    // ---------------------------------------------------------- Cancel
    public Api.Order cancel(UUID memberId, String orderId, Api.CancelOrderRequest request) {
        Order order = orders.findWithLockByIdAndMemberId(Ids.parse(orderId, "ORDER_NOT_FOUND"), memberId)
                .orElseThrow(OrderService::notFound);
        Instant now = Instant.now(clock);

        if (!order.isCancellable(now)) {
            String detail = switch (order.getStatus()) {
                case CANCELLED -> "O pedido já foi cancelado.";
                case SHIPPED, DELIVERED -> "O pedido já foi enviado e não pode mais ser cancelado.";
                default -> "O prazo de 48 horas para cancelamento expirou em " + order.getCancellableUntil() + ".";
            };
            throw ApiException.conflict("ORDER_NOT_CANCELLABLE", "Pedido não pode ser cancelado", detail);
        }

        // estorno do pagamento aprovado
        for (Payment p : order.getPayments()) {
            if (p.getStatus() == PaymentStatus.SUCCEEDED) {
                p.setStatus(PaymentStatus.REFUNDED);
                p.setRefundedAt(now);
            }
        }
        // devolve estoque (produtos bloqueados em ordem determinística)
        Map<UUID, Product> locked = products.lockAllById(
                        order.getItems().stream().map(i -> i.getProduct().getId()).toList())
                .stream().collect(Collectors.toMap(Product::getId, p -> p));
        for (OrderItem oi : order.getItems()) {
            Product p = locked.get(oi.getProduct().getId());
            p.setStockQuantity(p.getStockQuantity() + oi.getQuantity());
            p.setCopiesSold(Math.max(0, p.getCopiesSold() - oi.getQuantity()));
        }
        // devolve pontos de presente
        Member member = members.findByIdForUpdate(order.getMember().getId()).orElseThrow();
        member.setGiftPoints(member.getGiftPoints() + order.getGiftPointsRedeemed());

        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(now);
        order.setCancelReason(request == null ? null : request.reason());
        return mapper.order(order);
    }

    // --------------------------------------------------------- Helpers
    private Pricing price(Member member, List<CartItem> items, String couponCode, Integer pointsRequested) {
        if (items.isEmpty()) {
            throw ApiException.unprocessable("CART_EMPTY", "Carrinho vazio",
                    "Adicione ao menos um produto ao carrinho antes do checkout.");
        }
        BigDecimal itemsTotal = items.stream()
                .map(i -> i.getProduct().getPrice().multiply(BigDecimal.valueOf(i.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal tax = scale(itemsTotal.multiply(props.taxRate()));
        boolean physical = items.stream().anyMatch(i -> i.getProduct().getFormat() != ProductFormat.EBOOK);
        BigDecimal delivery = !physical || itemsTotal.compareTo(props.freeShippingThreshold()) >= 0
                ? BigDecimal.ZERO : props.deliveryCharge();

        String code = couponCode == null || couponCode.isBlank() ? null : couponCode.trim().toUpperCase();
        BigDecimal couponDiscount = BigDecimal.ZERO;
        if (code != null) {
            Coupon coupon = coupons.findById(code)
                    .filter(c -> c.isActive() && (c.getExpiresAt() == null || c.getExpiresAt().isAfter(Instant.now(clock))))
                    .orElseThrow(() -> ApiException.unprocessable("INVALID_COUPON", "Cupom inválido",
                            "O cupom \"" + code + "\" é inválido ou expirou."));
            couponDiscount = scale(itemsTotal.multiply(BigDecimal.valueOf(coupon.getPercentOff()))
                    .divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        }

        int points = pointsRequested == null ? 0 : pointsRequested;
        if (points > member.getGiftPoints()) {
            throw ApiException.unprocessable("INSUFFICIENT_GIFT_POINTS", "Pontos insuficientes",
                    "Saldo de pontos de presente: " + member.getGiftPoints() + ".");
        }
        BigDecimal pointsDiscount = scale(props.pointValue().multiply(BigDecimal.valueOf(points)));
        BigDecimal payable = itemsTotal.add(tax).add(delivery).subtract(couponDiscount);
        if (pointsDiscount.compareTo(payable) > 0) {
            throw ApiException.unprocessable("GIFT_POINTS_EXCEED_TOTAL", "Pontos excedem o total",
                    "O resgate de pontos não pode ser maior que o valor a pagar.");
        }
        BigDecimal grand = scale(payable.subtract(pointsDiscount));
        return new Pricing(scale(itemsTotal), tax, delivery, couponDiscount, pointsDiscount, grand, code, points);
    }

    private Api.OrderTotals toTotals(Pricing p) {
        return new Api.OrderTotals(mapper.money(p.itemsTotal()), mapper.money(p.tax()), mapper.money(p.delivery()),
                mapper.money(p.couponDiscount()), mapper.money(p.pointsDiscount()),
                mapper.money(p.couponDiscount().add(p.pointsDiscount())), mapper.money(p.grandTotal()));
    }

    private Address findAddress(UUID memberId, String addressId) {
        UUID id;
        try {
            id = UUID.fromString(addressId);
        } catch (IllegalArgumentException e) {
            throw ApiException.validation(List.of(new ApiException.FieldError("shippingAddressId", "Endereço inválido")));
        }
        return addresses.findByIdAndMemberId(id, memberId).orElseThrow(() -> ApiException.validation(
                List.of(new ApiException.FieldError("shippingAddressId", "Endereço não encontrado"))));
    }

    private static BigDecimal scale(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }

    private static ApiException notFound() {
        return ApiException.notFound("ORDER_NOT_FOUND", "Pedido não encontrado.");
    }
}
