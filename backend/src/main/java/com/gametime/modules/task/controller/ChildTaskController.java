package com.gametime.modules.task.controller;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.MyTaskResponse;
import com.gametime.modules.task.service.ChildTaskService;
import com.gametime.shared.response.PageResponse;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * As tarefas do ponto de vista do filho (US06, US07, US07a).
 *
 * <p>Recurso separado de {@code /tasks} de propósito. Não é a mesma lista com outro filtro:
 * o pai vê todas as tarefas da família com quem está em cada uma, e o filho vê só o que
 * pode fazer. Misturar os dois num endpoint só faria a autorização depender de um
 * {@code if} no meio do serviço, em vez da anotação na classe.</p>
 */
@RestController
@RequestMapping("/my-tasks")
@PreAuthorize("hasRole('CHILD')")
public class ChildTaskController {

    private final ChildTaskService childTaskService;

    public ChildTaskController(ChildTaskService childTaskService) {
        this.childTaskService = childTaskService;
    }

    @GetMapping
    public ResponseEntity<PageResponse<MyTaskResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser child,
            Pageable pageable) {

        return ResponseEntity.ok(childTaskService.listOpenTasks(child, pageable));
    }

    /** US07a — "Pegar tarefa". */
    @PostMapping("/{taskId}/claim")
    public ResponseEntity<MyTaskResponse> claim(
            @AuthenticationPrincipal AuthenticatedUser child,
            @PathVariable UUID taskId) {

        return ResponseEntity.ok(childTaskService.claim(child, taskId));
    }

    /** US07 — "Concluir". */
    @PostMapping("/{taskId}/complete")
    public ResponseEntity<MyTaskResponse> complete(
            @AuthenticationPrincipal AuthenticatedUser child,
            @PathVariable UUID taskId) {

        return ResponseEntity.ok(childTaskService.complete(child, taskId));
    }
}
