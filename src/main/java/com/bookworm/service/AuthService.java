package com.bookworm.service;

import com.bookworm.config.BookwormProperties;
import com.bookworm.domain.Member;
import com.bookworm.domain.RevokedToken;
import com.bookworm.domain.Role;
import com.bookworm.dto.Api;
import com.bookworm.repository.MemberRepository;
import com.bookworm.repository.RevokedTokenRepository;
import com.bookworm.web.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final MemberRepository members;
    private final RevokedTokenRepository revokedTokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final BookwormProperties props;
    private final Mapper mapper;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Api.AuthToken login(Api.LoginRequest request) {
        Member member = members.findByEmailIgnoreCase(request.email().trim())
                .filter(m -> passwordEncoder.matches(request.password(), m.getPasswordHash()))
                .orElseThrow(() -> ApiException.unauthorized("E-mail ou senha inválidos."));

        Instant now = Instant.now(clock);
        long ttl = props.jwt().expiration().toSeconds();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .id(UUID.randomUUID().toString())
                .subject(member.getId().toString())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(ttl))
                .claim("role", member.getRole().name())
                .claim("entitlements", member.entitlementList())
                .build();
        String token = jwtEncoder.encode(
                JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
        return new Api.AuthToken(token, "Bearer", ttl, mapper.member(member));
    }

    @Transactional
    public Api.Member register(Api.RegisterRequest request) {
        String email = request.email().trim();
        if (members.findByEmailIgnoreCase(email).isPresent()) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "E-mail já cadastrado",
                    "Já existe um usuário com este e-mail.");
        }
        Member member = new Member();
        member.setId(UUID.randomUUID());
        member.setName(request.name().trim());
        member.setEmail(email);
        member.setPasswordHash(passwordEncoder.encode(request.password()));
        member.setRole(Role.REGISTERED_USER);
        member.setEntitlements("catalog:books");
        try {
            members.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            throw ApiException.conflict("EMAIL_ALREADY_REGISTERED", "E-mail já cadastrado",
                    "Já existe um usuário com este e-mail.");
        }
        return mapper.member(member);
    }

    @Transactional
    public void logout(Jwt jwt) {
        Instant now = Instant.now(clock);
        revokedTokens.deleteByExpiresAtBefore(now);
        RevokedToken revoked = new RevokedToken();
        revoked.setJti(jwt.getId());
        revoked.setExpiresAt(jwt.getExpiresAt());
        revokedTokens.save(revoked);
    }

    @Transactional(readOnly = true)
    public Api.Member currentMember(UUID id) {
        return mapper.member(members.findById(id)
                .orElseThrow(() -> ApiException.unauthorized("Membro não encontrado.")));
    }

    @Transactional(readOnly = true)
    public Api.GiftPointsBalance giftPoints(UUID id) {
        Member m = members.findById(id).orElseThrow(() -> ApiException.unauthorized("Membro não encontrado."));
        return new Api.GiftPointsBalance(m.getGiftPoints(), mapper.money(props.pointValue()));
    }
}
