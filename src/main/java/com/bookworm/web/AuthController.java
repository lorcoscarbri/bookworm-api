package com.bookworm.web;

import com.bookworm.dto.Api;
import com.bookworm.security.CurrentMember;
import com.bookworm.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class AuthController {

    private final AuthService auth;

    @PostMapping("/auth/login")
    public Api.AuthToken login(@Valid @RequestBody Api.LoginRequest request) {
        return auth.login(request);
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public Api.Member register(@Valid @RequestBody Api.RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping("/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() {
        auth.logout(CurrentMember.jwt());
    }

    @GetMapping("/members/me")
    public Api.Member me() {
        return auth.currentMember(CurrentMember.id());
    }

    @GetMapping("/members/me/gift-points")
    public Api.GiftPointsBalance giftPoints() {
        return auth.giftPoints(CurrentMember.id());
    }
}
