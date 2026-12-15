package com.bookworm.service;

import com.bookworm.domain.Author;
import com.bookworm.domain.Product;
import com.bookworm.domain.ProductFormat;
import com.bookworm.dto.Api;
import com.bookworm.repository.BrandRepository;
import com.bookworm.repository.CategoryRepository;
import com.bookworm.repository.OrderRepository;
import com.bookworm.repository.ProductRepository;
import com.bookworm.web.ApiException;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import com.bookworm.domain.OrderStatus;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogService {

    private static final int HOME_SECTION_SIZE = 10;

    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final ProductRepository products;
    private final OrderRepository orders;
    private final Mapper mapper;

    public Api.Items<Api.Category> listCategories() {
        return new Api.Items<>(categories.findAllByOrderByNameAsc().stream().map(mapper::category).toList());
    }

    public Api.Items<Api.Brand> listBrands(String categoryId) {
        var list = categoryId == null
                ? brands.findAllByOrderByNameAsc()
                : brands.findByCategory(Ids.parseField(categoryId, "categoryId"));
        return new Api.Items<>(list.stream().map(mapper::brand).toList());
    }

    public Api.ProductPage listProducts(String categoryId, String brandId, String q, String language,
                                        ProductFormat format, BigDecimal minPrice, BigDecimal maxPrice,
                                        String sort, int page, int size) {
        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw ApiException.validation(List.of(
                    new ApiException.FieldError("minPrice", "minPrice não pode ser maior que maxPrice")));
        }
        UUID category = categoryId == null ? null : Ids.parseField(categoryId, "categoryId");
        UUID brand = brandId == null ? null : Ids.parseField(brandId, "brandId");

        Specification<Product> spec = (root, query, cb) -> {
            query.distinct(true);
            List<Predicate> ps = new ArrayList<>();
            if (category != null) {
                ps.add(cb.equal(root.join("categories", JoinType.INNER).get("id"), category));
            }
            if (brand != null) {
                ps.add(cb.equal(root.get("brand").get("id"), brand));
            }
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
                Join<Product, Author> authors = root.join("authors", JoinType.LEFT);
                ps.add(cb.or(cb.like(cb.lower(root.get("title")), like),
                        cb.like(cb.lower(root.get("isbn")), like),
                        cb.like(cb.lower(authors.get("name")), like)));
            }
            if (language != null && !language.isBlank()) {
                ps.add(cb.equal(cb.lower(root.get("language")), language.trim().toLowerCase(Locale.ROOT)));
            }
            if (format != null) {
                ps.add(cb.equal(root.get("format"), format));
            }
            if (minPrice != null) {
                ps.add(cb.greaterThanOrEqualTo(root.get("price"), minPrice));
            }
            if (maxPrice != null) {
                ps.add(cb.lessThanOrEqualTo(root.get("price"), maxPrice));
            }
            return cb.and(ps.toArray(Predicate[]::new));
        };

        Page<Product> result = products.findAll(spec, PageRequest.of(page, size, sortFor(sort)));
        return new Api.ProductPage(result.getContent().stream().map(mapper::productSummary).toList(),
                new Api.PageMeta(result.getNumber(), result.getSize(), result.getTotalElements(),
                        result.getTotalPages()));
    }

    private Sort sortFor(String sort) {
        Sort byTitle = Sort.by("title");
        return switch (sort == null ? "relevance" : sort) {
            case "price_asc" -> Sort.by("price").and(byTitle);
            case "price_desc" -> Sort.by(Sort.Direction.DESC, "price").and(byTitle);
            case "newest" -> Sort.by(Sort.Direction.DESC, "createdAt").and(byTitle);
            case "best_selling", "relevance" -> Sort.by(Sort.Direction.DESC, "copiesSold").and(byTitle);
            default -> throw ApiException.validation(List.of(new ApiException.FieldError("sort",
                    "Valores aceitos: relevance, price_asc, price_desc, newest, best_selling")));
        };
    }

    public Api.ProductDetail getProduct(String productId, String postalCode) {
        return mapper.productDetail(find(productId), postalCode);
    }

    public Api.RelatedProducts related(String productId, int limit) {
        Product product = find(productId);
        Pageable top = PageRequest.of(0, limit);
        Set<UUID> categoryIds = ids(product.getCategories().stream().map(c -> c.getId()));
        Set<UUID> authorIds = ids(product.getAuthors().stream().map(a -> a.getId()));

        List<Api.ProductSummary> upSell = categoryIds.isEmpty() ? List.of()
                : products.findUpSell(product.getId(), categoryIds, product.getPrice(), top).stream()
                .map(mapper::productSummary).toList();
        List<Api.ProductSummary> crossSell = product.getBrand() == null && authorIds.isEmpty() ? List.of()
                : products.findCrossSell(product.getId(), product.getBrand() == null ? NO_ID
                        : product.getBrand().getId(), authorIds.isEmpty() ? Set.of(NO_ID) : authorIds, top)
                .stream().map(mapper::productSummary).toList();
        return new Api.RelatedProducts(upSell, crossSell);
    }

    public Api.ProductSummaryList recommendations(UUID memberId, int limit) {
        return new Api.ProductSummaryList(recommend(memberId, limit));
    }

    public Api.HomePage home(UUID memberIdOrNull) {
        Pageable top = PageRequest.of(0, HOME_SECTION_SIZE);
        List<Api.ProductSummary> recommended = memberIdOrNull == null
                ? popular(top) : recommend(memberIdOrNull, HOME_SECTION_SIZE);
        return new Api.HomePage(
                categories.findAllByOrderByNameAsc().stream().map(mapper::category).toList(),
                recommended,
                popular(top),
                products.findAll(PageRequest.of(0, HOME_SECTION_SIZE,
                        Sort.by(Sort.Direction.DESC, "createdAt"))).stream().map(mapper::productSummary).toList());
    }

    private List<Api.ProductSummary> popular(Pageable top) {
        return products.findAll(PageRequest.of(0, top.getPageSize(),
                        Sort.by(Sort.Direction.DESC, "copiesSold"))).stream()
                .map(mapper::productSummary).toList();
    }

    /** Categorias dos livros já comprados definem as recomendações; sem histórico, cai nos mais populares. */
    private List<Api.ProductSummary> recommend(UUID memberId, int limit) {
        Pageable top = PageRequest.of(0, limit);
        List<Product> purchased = orders.findPurchasedProducts(memberId, OrderStatus.CANCELLED);
        Set<UUID> purchasedIds = ids(purchased.stream().map(Product::getId));
        Set<UUID> categoryIds = ids(purchased.stream().flatMap(p -> p.getCategories().stream())
                .map(c -> c.getId()));

        List<Product> result = new ArrayList<>();
        if (!categoryIds.isEmpty()) {
            result.addAll(products.findRecommended(categoryIds, excluded(purchasedIds), top));
        }
        if (result.size() < limit) {
            // completa com os mais populares ainda não comprados nem listados
            Set<UUID> skip = new HashSet<>(purchasedIds);
            result.forEach(p -> skip.add(p.getId()));
            products.findAll(PageRequest.of(0, limit + skip.size(), Sort.by(Sort.Direction.DESC, "copiesSold")))
                    .stream().filter(p -> !skip.contains(p.getId()) && p.isAvailable())
                    .limit(limit - result.size()).forEach(result::add);
        }
        return result.stream().map(mapper::productSummary).toList();
    }

    private Product find(String productId) {
        return products.findById(Ids.parse(productId, "PRODUCT_NOT_FOUND"))
                .orElseThrow(() -> ApiException.notFound("PRODUCT_NOT_FOUND", "Produto não encontrado."));
    }

    private static final UUID NO_ID = new UUID(0, 0);

    private static Set<UUID> ids(Stream<UUID> stream) {
        return new HashSet<>(stream.toList());
    }

    private static Set<UUID> excluded(Set<UUID> ids) {
        return ids.isEmpty() ? Set.of(NO_ID) : ids;
    }
}
