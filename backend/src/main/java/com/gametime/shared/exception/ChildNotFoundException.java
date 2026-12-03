package com.gametime.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * O filho indicado não existe <b>nesta família</b>.
 *
 * <p>A mensagem e o status são os mesmos para "não existe" e "existe em outra família".
 * Isso é deliberado: responder algo diferente nos dois casos transformaria o endpoint num
 * verificador de existência de usuários de outras famílias.</p>
 */
public class ChildNotFoundException extends BusinessException {

    public ChildNotFoundException() {
        super(HttpStatus.NOT_FOUND, "Filho não encontrado nesta família");
    }
}
