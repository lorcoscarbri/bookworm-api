package com.bookworm.domain;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
public class Product {

    @Id
    private UUID id;

    private String title;
    private String shortDescription;

    @Column(columnDefinition = "text")
    private String description;

    private String isbn;

    @Enumerated(EnumType.STRING)
    private ProductFormat format;

    private String language;
    private BigDecimal price;
    private String coverImageUrl;
    private int stockQuantity;
    private BigDecimal averageRating;
    private long copiesSold;
    private Instant createdAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "brand_id")
    private Brand brand;

    @ManyToMany
    @JoinTable(name = "product_author",
            joinColumns = @JoinColumn(name = "product_id"),
            inverseJoinColumns = @JoinColumn(name = "author_id"))
    private Set<Author> authors = new LinkedHashSet<>();

    @ManyToMany
    @JoinTable(name = "product_category",
            joinColumns = @JoinColumn(name = "product_id"),
            inverseJoinColumns = @JoinColumn(name = "category_id"))
    private Set<Category> categories = new LinkedHashSet<>();

    public boolean isAvailable() {
        return stockQuantity > 0;
    }
}
