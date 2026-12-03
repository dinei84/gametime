package com.gametime.shared.exception;

import org.springframework.http.HttpStatus;

/**
 * Outro filho chegou primeiro numa tarefa pública (US07a).
 *
 * <p>409, e não 404: a tarefa existe e o filho tinha razão em tentar. Dizer "não
 * encontrada" faria parecer erro dele.</p>
 */
public class TaskAlreadyClaimedException extends BusinessException {

    public TaskAlreadyClaimedException() {
        super(HttpStatus.CONFLICT, "Outro filho pegou esta tarefa primeiro");
    }
}
