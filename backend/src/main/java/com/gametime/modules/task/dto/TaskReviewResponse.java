package com.gametime.modules.task.dto;

import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;

import java.util.UUID;

/**
 * O resultado de uma revisão, como o responsável a vê (US08, US10).
 *
 * <p>Devolve o saldo do filho já atualizado para que a tela não precise de uma segunda
 * requisição para mostrar o efeito da aprovação — é o "reflete em tempo real aprovações
 * recentes" da US10, do lado de quem aprovou.</p>
 *
 * @param taskId          a tarefa revisada
 * @param title           título, para a mensagem de confirmação
 * @param status          APPROVED ou REJECTED
 * @param childId         o filho revisado
 * @param childName       nome dele
 * @param creditedMinutes quanto foi creditado; zero numa rejeição
 * @param balanceMinutes  o saldo do filho depois da revisão
 */
public record TaskReviewResponse(
        UUID taskId,
        String title,
        AssignmentStatus status,
        UUID childId,
        String childName,
        int creditedMinutes,
        int balanceMinutes) {

    public static TaskReviewResponse of(Task task, TaskAssignment assignment,
                                        AssignmentStatus status,
                                        int creditedMinutes, int balanceMinutes) {
        return new TaskReviewResponse(
                task.getId(),
                task.getTitle(),
                status,
                assignment.getUser().getId(),
                assignment.getUser().getName(),
                creditedMinutes,
                balanceMinutes);
    }
}
