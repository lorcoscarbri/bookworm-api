package com.bookworm.service;

import com.bookworm.domain.CartItem;
import com.bookworm.domain.Member;
import com.bookworm.domain.Product;
import com.bookworm.dto.Api;
import com.bookworm.repository.CartItemRepository;
import com.bookworm.repository.MemberRepository;
import com.bookworm.repository.ProductRepository;
import com.bookworm.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class CartService {

    private final CartItemRepository cartItems;
    private final ProductRepository products;
    private final MemberRepository members;
    private final Mapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Api.Cart get(UUID memberId) {
        return toCart(cartItems.findByMemberIdOrderByCreatedAtAsc(memberId));
    }

    public void clear(UUID memberId) {
        cartItems.deleteByMemberId(memberId);
    }

    public Api.Cart add(UUID memberId, Api.AddCartItemRequest request) {
        UUID productId = Ids.parseField(request.productId(), "productId");
        int quantity = request.quantity() == null ? 1 : request.quantity();
        Product product = products.findById(productId)
                .orElseThrow(() -> ApiException.notFound("PRODUCT_NOT_FOUND", "Produto não encontrado."));
        // serializa as alterações do carrinho do mesmo membro
        Member member = members.findByIdForUpdate(memberId)
                .orElseThrow(() -> ApiException.unauthorized("Membro não encontrado."));

        CartItem item = cartItems.findByMemberIdAndProductId(memberId, productId).orElse(null);
        int newQuantity = (item == null ? 0 : item.getQuantity()) + quantity;
        requireStock(product, newQuantity);

        if (item == null) {
            item = new CartItem();
            item.setId(UUID.randomUUID());
            item.setMember(member);
            item.setProduct(product);
            item.setCreatedAt(Instant.now(clock));
        }
        item.setQuantity(newQuantity);
        cartItems.save(item);
        return get(memberId);
    }

    public Api.Cart update(UUID memberId, String itemId, Api.UpdateCartItemRequest request) {
        CartItem item = findItem(memberId, itemId);
        requireStock(item.getProduct(), request.quantity());
        item.setQuantity(request.quantity());
        return get(memberId);
    }

    public Api.Cart remove(UUID memberId, String itemId) {
        cartItems.delete(findItem(memberId, itemId));
        cartItems.flush();
        return get(memberId);
    }

    private CartItem findItem(UUID memberId, String itemId) {
        return cartItems.findByIdAndMemberId(Ids.parse(itemId, "CART_ITEM_NOT_FOUND"), memberId)
                .orElseThrow(() -> ApiException.notFound("CART_ITEM_NOT_FOUND", "Item do carrinho não encontrado."));
    }

    private void requireStock(Product product, int quantity) {
        if (!product.isAvailable() || quantity > product.getStockQuantity()) {
            throw ApiException.conflict("OUT_OF_STOCK", "Produto sem estoque suficiente",
                    "Estoque disponível de \"" + product.getTitle() + "\": " + product.getStockQuantity() + ".");
        }
    }

    Api.Cart toCart(List<CartItem> items) {
        BigDecimal subtotal = BigDecimal.ZERO;
        int count = 0;
        List<Api.CartItem> dtos = new java.util.ArrayList<>();
        for (CartItem i : items) {
            BigDecimal line = i.getProduct().getPrice().multiply(BigDecimal.valueOf(i.getQuantity()));
            subtotal = subtotal.add(line);
            count += i.getQuantity();
            dtos.add(new Api.CartItem(i.getId().toString(), mapper.productSummary(i.getProduct()), i.getQuantity(),
                    mapper.money(i.getProduct().getPrice()), mapper.money(line)));
        }
        return new Api.Cart(dtos, count, mapper.money(subtotal));
    }
}
