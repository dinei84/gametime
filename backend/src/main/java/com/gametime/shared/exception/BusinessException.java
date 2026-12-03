package com.gametime.shared.exception;

import org.springframework.http.HttpStatus;

/** Erro de regra de negócio, com o status HTTP que deve chegar ao cliente. */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;

    public BusinessException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
