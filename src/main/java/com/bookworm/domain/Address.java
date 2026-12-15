package com.bookworm.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Address {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id")
    private Member member;

    private String firstName;
    private String lastName;
    private String email;
    private String line1;
    private String line2;
    private String city;
    private String state;
    private String postalCode;
    private String country;
    private String phone;

    @Column(name = "default_address")
    private boolean defaultAddress;

    /** false quando o endereço foi informado só para um pedido (saveAddress=false). */
    private boolean saved = true;

    private Instant createdAt;
}
