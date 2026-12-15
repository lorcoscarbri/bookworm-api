package com.bookworm.service;

import com.bookworm.domain.Product;
import com.bookworm.domain.ProductFormat;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDate;

/** Estimativa simulada de entrega: e-books são imediatos; livros físicos dependem da região (CEP). */
@Component
public class DeliveryEstimator {

    private final Clock clock;

    public DeliveryEstimator(Clock clock) {
        this.clock = clock;
    }

    public LocalDate estimate(Product product, String postalCode) {
        LocalDate today = LocalDate.now(clock);
        if (product.getFormat() == ProductFormat.EBOOK) {
            return today;
        }
        int days = 3;
        if (postalCode != null && !postalCode.isBlank()) {
            char first = postalCode.trim().charAt(0);
            if (Character.isDigit(first)) {
                days = first <= '3' ? 2 : 5;
            }
        }
        return today.plusDays(days);
    }
}
