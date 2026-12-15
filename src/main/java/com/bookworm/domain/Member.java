package com.bookworm.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Member {

    @Id
    private UUID id;

    private String name;

    @Column(unique = true)
    private String email;

    private String passwordHash;

    @Enumerated(EnumType.STRING)
    private Role role;

    /** Direitos separados por vírgula (ex.: catalog:books,catalog:admin). */
    private String entitlements = "";

    private int giftPoints;

    public List<String> entitlementList() {
        return entitlements == null || entitlements.isBlank()
                ? List.of()
                : Arrays.stream(entitlements.split(",")).map(String::trim).toList();
    }
}
