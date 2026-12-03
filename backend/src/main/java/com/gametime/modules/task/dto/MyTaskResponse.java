package com.gametime.modules.task.dto;

import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.entity.TaskCategory;
import com.gametime.modules.task.entity.TaskType;

import java.util.UUID;

/**
 * Uma tarefa como o <b>filho</b> a vê (US06).
 *
 * <p>Não carrega quem criou, nem a família, nem os outros filhos: é a lista de quem vai
 * fazer a tarefa, não a de quem administra. {@code status} nulo significa uma tarefa
 * pública que ninguém pegou — a única situação em que não existe vínculo.</p>
 */
public record MyTaskResponse(
        UUID id,
        String title,
        String description,
        TaskCategory category,
        TaskType type,
        int rewardMinutes,
        AssignmentStatus status) {

    public static MyTaskResponse from(Task task, TaskAssignment assignment) {
        return new MyTaskResponse(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getCategory(),
                task.getType(),
                assignment == null ? task.getRewardMinutes() : assignment.getRewardMinutes(),
                assignment == null ? null : assignment.getStatus());
    }
}
