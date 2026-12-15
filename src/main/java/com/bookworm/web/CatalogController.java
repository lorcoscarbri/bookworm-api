package com.bookworm.web;

import com.bookworm.domain.ProductFormat;
import com.bookworm.dto.Api;
import com.bookworm.security.CurrentMember;
import com.bookworm.service.CatalogService;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

@RestController
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalog;

    @GetMapping("/home")
    public Api.HomePage home() {
        return catalog.home(CurrentMember.idOrNull());
    }

    @GetMapping("/recommendations")
    public Api.ProductSummaryList recommendations(@RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
        return catalog.recommendations(CurrentMember.id(), limit);
    }

    @GetMapping("/categories")
    public Api.Items<Api.Category> categories() {
        return catalog.listCategories();
    }

    @GetMapping("/brands")
    public Api.Items<Api.Brand> brands(@RequestParam(required = false) String categoryId) {
        return catalog.listBrands(categoryId);
    }

    @GetMapping("/products")
    public Api.ProductPage products(
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) String brandId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String language,
            @RequestParam(required = false) ProductFormat format,
            @RequestParam(required = false) @DecimalMin("0") BigDecimal minPrice,
            @RequestParam(required = false) @DecimalMin("0") BigDecimal maxPrice,
            @RequestParam(defaultValue = "relevance") String sort,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return catalog.listProducts(categoryId, brandId, q, language, format, minPrice, maxPrice, sort, page, size);
    }

    @GetMapping("/products/{productId}")
    public Api.ProductDetail product(@PathVariable String productId,
                                     @RequestParam(required = false) String postalCode) {
        return catalog.getProduct(productId, postalCode);
    }

    @GetMapping("/products/{productId}/related")
    public Api.RelatedProducts related(@PathVariable String productId,
                                       @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        return catalog.related(productId, limit);
    }
}
