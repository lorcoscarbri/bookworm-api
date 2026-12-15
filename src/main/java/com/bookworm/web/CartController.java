package com.bookworm.web;

import com.bookworm.dto.Api;
import com.bookworm.security.CurrentMember;
import com.bookworm.service.CartService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cart;

    @GetMapping
    public Api.Cart get() {
        return cart.get(CurrentMember.id());
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clear() {
        cart.clear(CurrentMember.id());
    }

    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    public Api.Cart add(@Valid @RequestBody Api.AddCartItemRequest request) {
        return cart.add(CurrentMember.id(), request);
    }

    @PatchMapping("/items/{itemId}")
    public Api.Cart update(@PathVariable String itemId, @Valid @RequestBody Api.UpdateCartItemRequest request) {
        return cart.update(CurrentMember.id(), itemId, request);
    }

    @DeleteMapping("/items/{itemId}")
    public Api.Cart remove(@PathVariable String itemId) {
        return cart.remove(CurrentMember.id(), itemId);
    }
}
