package com.gametime.modules.task.controller;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.TaskReviewResponse;
import com.gametime.modules.task.service.TaskReviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Revisão de tarefas concluídas (US08).
 *
 * <p>Controller próprio, separado do {@code TaskController}, porque a autorização destes
 * dois endpoints vai divergir: o RF01 diz que o responsável convidado ({@code GUARDIAN})
 * aprova tarefas, mas não altera as regras da família. Enquanto não existir o fluxo de
 * convite (US04) nenhum guardião pode ser criado, então liberar o papel agora seria
 * publicar uma permissão que ninguém consegue exercer e nenhum teste consegue cobrir. Fica
 * em {@code PARENT}, e a classe separada é o lugar onde essa linha será mudada — de um
 * jeito que não mexe em criar nem listar tarefas.</p>
 */
@RestController
@RequestMapping("/tasks")
@PreAuthorize("hasRole('PARENT')")
public class TaskReviewController {

    private final TaskReviewService taskReviewService;

    public TaskReviewController(TaskReviewService taskReviewService) {
        this.taskReviewService = taskReviewService;
    }

    @PostMapping("/{taskId}/approve")
    public ResponseEntity<TaskReviewResponse> approve(
            @AuthenticationPrincipal AuthenticatedUser reviewer,
            @PathVariable UUID taskId) {

        return ResponseEntity.ok(taskReviewService.approve(reviewer, taskId));
    }

    @PostMapping("/{taskId}/reject")
    public ResponseEntity<TaskReviewResponse> reject(
            @AuthenticationPrincipal AuthenticatedUser reviewer,
            @PathVariable UUID taskId) {

        return ResponseEntity.ok(taskReviewService.reject(reviewer, taskId));
    }
}
