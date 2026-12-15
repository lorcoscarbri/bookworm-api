package com.bookworm.repository;

import com.bookworm.domain.Address;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AddressRepository extends JpaRepository<Address, UUID> {
    List<Address> findByMemberIdAndSavedTrueOrderByDefaultAddressDescCreatedAtDesc(UUID memberId);

    List<Address> findByMemberIdAndSavedTrueAndDefaultAddressTrue(UUID memberId);

    Optional<Address> findByIdAndMemberId(UUID id, UUID memberId);
}
