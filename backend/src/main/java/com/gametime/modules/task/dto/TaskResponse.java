package com.gametime.modules.task.dto;

import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.entity.TaskCategory;
import com.gametime.modules.task.entity.TaskType;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Uma tarefa como o pai a vê.
 *
 * <p>{@code assignee} é nulo quando ninguém está vinculado à tarefa. Numa tarefa pública
 * isso significa "ainda disponível para todos"; é a ausência de vínculo que a mantém
 * disponível, conforme o ADR-007.</p>
 */
public record TaskResponse(
        UUID id,
        String title,
        String description,
        TaskCategory category,
        TaskType type,
        int rewardMinutes,
        boolean active,
        LocalDateTime createdAt,
        Assignee assignee) {

    /** O filho vinculado à tarefa e em que ponto ele está. */
    public record Assignee(UUID id, String name, AssignmentStatus status) {

        public static Assignee from(TaskAssignment assignment) {
            return new Assignee(
                    assignment.getUser().getId(),
                    assignment.getUser().getName(),
                    assignment.getStatus());
        }
    }

    public static TaskResponse from(Task task, TaskAssignment assignment) {
        return new TaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getCategory(),
                task.getType(),
                task.getRewardMinutes(),
                task.isActive(),
                task.getCreatedAt(),
                assignment == null ? null : Assignee.from(assignment));
    }
}
