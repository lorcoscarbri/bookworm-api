package com.bookworm.web;

import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.util.List;

/** Exceção de negócio convertida em resposta application/problem+json (RFC 7807). */
@Getter
public class ApiException extends RuntimeException {

    public record FieldError(String field, String message) {
    }

    private final HttpStatus status;
    private final String code;
    private final String title;
    private final List<FieldError> errors;

    public ApiException(HttpStatus status, String code, String title, String detail, List<FieldError> errors) {
        super(detail);
        this.status = status;
        this.code = code;
        this.title = title;
        this.errors = errors;
    }

    public static ApiException badRequest(String code, String title, String detail) {
        return new ApiException(HttpStatus.BAD_REQUEST, code, title, detail, List.of());
    }

    public static ApiException validation(List<FieldError> errors) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Requisição inválida",
                "Um ou mais campos são inválidos.", errors);
    }

    public static ApiException unauthorized(String detail) {
        return new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Não autenticado", detail, List.of());
    }

    public static ApiException notFound(String code, String detail) {
        return new ApiException(HttpStatus.NOT_FOUND, code, "Recurso não encontrado", detail, List.of());
    }

    public static ApiException conflict(String code, String title, String detail) {
        return new ApiException(HttpStatus.CONFLICT, code, title, detail, List.of());
    }

    public static ApiException unprocessable(String code, String title, String detail) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, code, title, detail, List.of());
    }
}
