package com.bookworm.security;

import com.bookworm.web.ApiException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.UUID;

public final class CurrentMember {

    private CurrentMember() {
    }

    /** Retorna o id do membro autenticado ou null para visitantes. */
    public static UUID idOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return UUID.fromString(jwt.getSubject());
        }
        return null;
    }

    public static UUID id() {
        UUID id = idOrNull();
        if (id == null) {
            throw ApiException.unauthorized("Autenticação necessária.");
        }
        return id;
    }

    public static Jwt jwt() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            return jwt;
        }
        throw ApiException.unauthorized("Autenticação necessária.");
    }
}
