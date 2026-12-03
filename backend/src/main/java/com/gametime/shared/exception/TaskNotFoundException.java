package com.gametime.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * A tarefa não existe, ou não está ao alcance de quem pediu.
 *
 * <p>Os dois casos respondem igual pelo mesmo motivo do {@code ChildNotFoundException}:
 * respostas diferentes transformariam o endpoint num verificador de existência de dados
 * de outras famílias.</p>
 */
public class TaskNotFoundException extends BusinessException {

    public TaskNotFoundException() {
        super(HttpStatus.NOT_FOUND, "Tarefa não encontrada");
    }
}
