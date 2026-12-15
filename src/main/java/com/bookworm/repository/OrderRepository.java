package com.bookworm.repository;

import com.bookworm.domain.Order;
import com.bookworm.domain.OrderStatus;
import com.bookworm.domain.Product;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID> {

    Page<Order> findByMemberId(UUID memberId, Pageable pageable);

    Page<Order> findByMemberIdAndStatus(UUID memberId, OrderStatus status, Pageable pageable);

    Optional<Order> findByIdAndMemberId(UUID id, UUID memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Order> findWithLockByIdAndMemberId(UUID id, UUID memberId);

    /** Produtos já comprados pelo membro (pedidos não cancelados). */
    @Query("select distinct i.product from Order o join o.items i "
            + "where o.member.id = :memberId and o.status <> :excluded")
    List<Product> findPurchasedProducts(UUID memberId, OrderStatus excluded);
}
