package com.bookworm.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Coupon {
    @Id
    private String code;
    private int percentOff;
    private boolean active;
    private Instant expiresAt;
}
