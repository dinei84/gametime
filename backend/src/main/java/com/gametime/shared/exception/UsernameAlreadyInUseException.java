package com.gametime.shared.exception;

import org.springframework.http.HttpStatus;

/** Lançada quando o usuário escolhido para o filho já pertence a outra pessoa. */
public class UsernameAlreadyInUseException extends BusinessException {

    public UsernameAlreadyInUseException(String username) {
        super(HttpStatus.CONFLICT, "O usuário '" + username + "' já está em uso. Escolha outro.");
    }
}
