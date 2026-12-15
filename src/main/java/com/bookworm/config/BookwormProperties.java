package com.bookworm.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;

@ConfigurationProperties("bookworm")
public record BookwormProperties(
        String currency,
        BigDecimal taxRate,
        BigDecimal pointValue,
        BigDecimal freeShippingThreshold,
        BigDecimal deliveryCharge,
        Jwt jwt) {

    public record Jwt(String secret, Duration expiration) {
    }
}
