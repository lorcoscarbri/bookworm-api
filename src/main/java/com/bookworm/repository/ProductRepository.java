package com.bookworm.repository;

import com.bookworm.domain.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id in :ids order by p.id")
    List<Product> lockAllById(Collection<UUID> ids);

    @Query("select distinct p from Product p join p.categories c "
            + "where c.id in :categoryIds and p.id <> :productId and p.price > :price and p.stockQuantity > 0 "
            + "order by p.averageRating desc")
    List<Product> findUpSell(UUID productId, Collection<UUID> categoryIds, BigDecimal price, Pageable pageable);

    @Query("select distinct p from Product p left join p.authors a "
            + "where p.id <> :productId and p.stockQuantity > 0 "
            + "and (p.brand.id = :brandId or a.id in :authorIds) "
            + "order by p.copiesSold desc")
    List<Product> findCrossSell(UUID productId, UUID brandId, Collection<UUID> authorIds, Pageable pageable);

    @Query("select distinct p from Product p join p.categories c "
            + "where c.id in :categoryIds and p.id not in :excludedIds and p.stockQuantity > 0 "
            + "order by p.copiesSold desc")
    List<Product> findRecommended(Collection<UUID> categoryIds, Collection<UUID> excludedIds, Pageable pageable);
}
