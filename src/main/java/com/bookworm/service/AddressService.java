package com.bookworm.service;

import com.bookworm.domain.Address;
import com.bookworm.domain.Member;
import com.bookworm.dto.Api;
import com.bookworm.repository.AddressRepository;
import com.bookworm.repository.MemberRepository;
import com.bookworm.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional
public class AddressService {

    private final AddressRepository addresses;
    private final MemberRepository members;
    private final Mapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Api.Items<Api.Address> list(UUID memberId) {
        return new Api.Items<>(addresses.findByMemberIdAndSavedTrueOrderByDefaultAddressDescCreatedAtDesc(memberId)
                .stream().map(mapper::address).toList());
    }

    public Api.Address create(UUID memberId, Api.AddressInput input) {
        Member member = members.findByIdForUpdate(memberId)
                .orElseThrow(() -> ApiException.unauthorized("Membro não encontrado."));
        return mapper.address(persist(member, input, true, Boolean.TRUE.equals(input.isDefault())));
    }

    /** Cria o endereço de um pedido; saved=false quando o membro não pediu para salvá-lo. */
    Address persist(Member member, Api.AddressInput input, boolean saved, boolean makeDefault) {
        boolean first = saved && addresses.findByMemberIdAndSavedTrueAndDefaultAddressTrue(member.getId()).isEmpty();
        boolean isDefault = saved && (makeDefault || first);
        if (isDefault) {
            addresses.findByMemberIdAndSavedTrueAndDefaultAddressTrue(member.getId())
                    .forEach(a -> a.setDefaultAddress(false));
        }
        Address a = new Address();
        a.setId(UUID.randomUUID());
        a.setMember(member);
        a.setFirstName(input.firstName().trim());
        a.setLastName(input.lastName().trim());
        a.setEmail(input.email());
        a.setLine1(input.line1().trim());
        a.setLine2(input.line2());
        a.setCity(input.city().trim());
        a.setState(input.state().trim());
        a.setPostalCode(input.postalCode().trim());
        a.setCountry(input.country().trim().toUpperCase(Locale.ROOT));
        a.setPhone(input.phone().trim());
        a.setDefaultAddress(isDefault);
        a.setSaved(saved);
        a.setCreatedAt(Instant.now(clock));
        return addresses.save(a);
    }
}
