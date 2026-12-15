package com.bookworm.web;

import com.bookworm.dto.Api;
import com.bookworm.security.CurrentMember;
import com.bookworm.service.AddressService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/addresses")
@RequiredArgsConstructor
public class AddressController {

    private final AddressService addresses;

    @GetMapping
    public Api.Items<Api.Address> list() {
        return addresses.list(CurrentMember.id());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Api.Address create(@Valid @RequestBody Api.AddressInput input) {
        return addresses.create(CurrentMember.id(), input);
    }
}
