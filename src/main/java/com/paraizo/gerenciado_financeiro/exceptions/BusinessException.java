package com.paraizo.gerenciado_financeiro.exceptions;

/** Regra de negocio violada (ex.: apagar categoria em uso). Vira HTTP 409. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
