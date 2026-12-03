package com.gametime.modules.task.controller;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.CreateTaskRequest;
import com.gametime.modules.task.dto.TaskResponse;
import com.gametime.modules.task.service.TaskService;
import com.gametime.shared.response.PageResponse;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Criação e listagem de tarefas (US05a, US05b). Exclusivo de {@code PARENT}.
 *
 * <p>A anotação está na classe pelo mesmo motivo do {@code ChildController}: endpoint novo
 * nasce protegido. A lista que o <b>filho</b> enxerga é outra coisa — outro recurso, outras
 * regras — e virá na US06, não aqui.</p>
 */
@RestController
@RequestMapping("/tasks")
@PreAuthorize("hasRole('PARENT')")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    public ResponseEntity<TaskResponse> create(
            @AuthenticationPrincipal AuthenticatedUser parent,
            @Valid @RequestBody CreateTaskRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(taskService.create(parent, request));
    }

    /**
     * Página de tarefas da família. O tamanho máximo é imposto pela configuração
     * {@code spring.data.web.pageable.max-page-size}, não por confiança no cliente.
     */
    @GetMapping
    public ResponseEntity<PageResponse<TaskResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser parent,
            Pageable pageable) {

        return ResponseEntity.ok(taskService.list(parent, pageable));
    }
}
