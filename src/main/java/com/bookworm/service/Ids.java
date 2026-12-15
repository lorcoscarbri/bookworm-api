package com.bookworm.service;

import com.bookworm.web.ApiException;

import java.util.List;
import java.util.UUID;

final class Ids {

    private Ids() {
    }

    /** Identificador de recurso inválido equivale a recurso inexistente (404). */
    static UUID parse(String value, String code) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.notFound(code, "O identificador informado não existe.");
        }
    }

    /** Identificador usado como filtro/corpo: formato inválido é erro de validação (400). */
    static UUID parseField(String value, String field) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw ApiException.validation(List.of(new ApiException.FieldError(field, "Identificador inválido")));
        }
    }
}
