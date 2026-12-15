package com.bookworm.web;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.validation.method.ParameterErrors;
import org.springframework.validation.method.ParameterValidationResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.util.ArrayList;
import java.util.List;

/** Converte todas as falhas em application/problem+json, como definido no OpenAPI. */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApi(ApiException ex, WebRequest request) {
        ProblemDetail pd = Problems.of(ex.getStatus(), ex.getCode(), ex.getTitle(), ex.getMessage(), ex.getErrors());
        return createResponseEntity(pd, new HttpHeaders(), ex.getStatus(), request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception ex, WebRequest request) {
        log.error("Erro inesperado", ex);
        ProblemDetail pd = Problems.of(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR",
                "Erro interno", "Ocorreu um erro inesperado.", null);
        return createResponseEntity(pd, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiException.FieldError> errors = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ApiException.FieldError(e.getField(), e.getDefaultMessage())).toList();
        return validation(errors, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ApiException.FieldError> errors = new ArrayList<>();
        for (ParameterValidationResult result : ex.getParameterValidationResults()) {
            if (result instanceof ParameterErrors pe) {
                for (FieldError fe : pe.getFieldErrors()) {
                    errors.add(new ApiException.FieldError(fe.getField(), fe.getDefaultMessage()));
                }
            } else {
                String name = result.getMethodParameter().getParameterName();
                result.getResolvableErrors().forEach(
                        e -> errors.add(new ApiException.FieldError(name, e.getDefaultMessage())));
            }
        }
        return validation(errors, headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        if (ex instanceof MethodArgumentTypeMismatchException m
                && m.getParameter().hasParameterAnnotation(PathVariable.class)) {
            // Identificador em formato inválido na URL equivale a recurso inexistente.
            ProblemDetail pd = Problems.of(HttpStatus.NOT_FOUND, "NOT_FOUND", "Recurso não encontrado",
                    "O identificador informado não existe.", null);
            return createResponseEntity(pd, headers, HttpStatus.NOT_FOUND, request);
        }
        String name = ex instanceof MethodArgumentTypeMismatchException m ? m.getName() : ex.getPropertyName();
        return validation(List.of(new ApiException.FieldError(name, "Valor inválido")), headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail pd = Problems.of(HttpStatus.BAD_REQUEST, "MALFORMED_REQUEST", "Requisição inválida",
                "Corpo da requisição ausente ou malformado.", null);
        return createResponseEntity(pd, headers, HttpStatus.BAD_REQUEST, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            org.springframework.web.bind.MissingServletRequestParameterException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return validation(List.of(new ApiException.FieldError(ex.getParameterName(), "Parâmetro obrigatório")),
                headers, request);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestPart(
            org.springframework.web.multipart.support.MissingServletRequestPartException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        return validation(List.of(new ApiException.FieldError(ex.getRequestPartName(), "Parte obrigatória")),
                headers, request);
    }

    /** Cabeçalho obrigatório ausente (ex.: Idempotency-Key) também vira 400. */
    @ExceptionHandler(org.springframework.web.bind.MissingRequestHeaderException.class)
    ResponseEntity<Object> handleMissingHeader(org.springframework.web.bind.MissingRequestHeaderException ex,
                                               WebRequest request) {
        return validation(List.of(new ApiException.FieldError(ex.getHeaderName(), "Cabeçalho obrigatório")),
                new HttpHeaders(), request);
    }

    @Override
    protected ResponseEntity<Object> createResponseEntity(Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        HttpHeaders h = new HttpHeaders();
        h.putAll(headers);
        if (body instanceof ProblemDetail) {
            h.setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        }
        return new ResponseEntity<>(body, h, statusCode);
    }

    private ResponseEntity<Object> validation(List<ApiException.FieldError> errors, HttpHeaders headers,
                                              WebRequest request) {
        ProblemDetail pd = Problems.of(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Requisição inválida",
                "Um ou mais campos são inválidos.", errors);
        return createResponseEntity(pd, headers, HttpStatus.BAD_REQUEST, request);
    }
}
