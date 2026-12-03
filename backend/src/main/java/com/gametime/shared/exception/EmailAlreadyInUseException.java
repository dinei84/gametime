package com.gametime.shared.exception;

import org.springframework.http.HttpStatus;

/** Lançada quando o e-mail informado no cadastro já pertence a outro usuário. */
public class EmailAlreadyInUseException extends BusinessException {

    public EmailAlreadyInUseException() {
        super(HttpStatus.CONFLICT, "E-mail já cadastrado");
    }
}
