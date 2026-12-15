package com.bookworm.repository;

import com.bookworm.domain.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CartItemRepository extends JpaRepository<CartItem, UUID> {
    List<CartItem> findByMemberIdOrderByCreatedAtAsc(UUID memberId);

    Optional<CartItem> findByIdAndMemberId(UUID id, UUID memberId);

    Optional<CartItem> findByMemberIdAndProductId(UUID memberId, UUID productId);

    void deleteByMemberId(UUID memberId);
}
