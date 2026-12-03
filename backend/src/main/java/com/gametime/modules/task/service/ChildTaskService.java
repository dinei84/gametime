package com.gametime.modules.task.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.MyTaskResponse;
import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.entity.TaskType;
import com.gametime.modules.task.repository.TaskAssignmentRepository;
import com.gametime.modules.task.repository.TaskRepository;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import com.gametime.shared.exception.TaskAlreadyClaimedException;
import com.gametime.shared.exception.TaskNotFoundException;
import com.gametime.shared.response.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** O que o filho pode fazer com as tarefas: ver, pegar e concluir (US06, US07, US07a). */
@Service
public class ChildTaskService {

    /** Os status em que o filho ainda tem algo a fazer. */
    private static final Set<AssignmentStatus> OPEN_STATUSES =
            Set.of(AssignmentStatus.AVAILABLE, AssignmentStatus.IN_PROGRESS);

    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;

    public ChildTaskService(TaskRepository taskRepository,
                            TaskAssignmentRepository assignmentRepository,
                            UserRepository userRepository) {
        this.taskRepository = taskRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
    }

    /**
     * Lista o que este filho pode fazer agora (US06).
     *
     * <p>Duas consultas: a página de tarefas e, para ela inteira, os vínculos deste filho.
     * Nunca uma consulta por tarefa.</p>
     */
    @Transactional(readOnly = true)
    public PageResponse<MyTaskResponse> listOpenTasks(AuthenticatedUser child, Pageable pageable) {
        Page<Task> tasks = taskRepository.findOpenForChild(
                child.getFamilyId(), child.getUserId(), TaskType.PUBLIC, OPEN_STATUSES, pageable);

        if (tasks.isEmpty()) {
            return PageResponse.of(tasks, task -> MyTaskResponse.from(task, null));
        }

        List<UUID> taskIds = tasks.getContent().stream().map(Task::getId).toList();

        Map<UUID, TaskAssignment> mine = assignmentRepository
                .findByTaskIdInAndUserId(taskIds, child.getUserId()).stream()
                .collect(Collectors.toMap(
                        assignment -> assignment.getTask().getId(),
                        Function.identity(),
                        (first, second) -> first));

        return PageResponse.of(tasks, task -> MyTaskResponse.from(task, mine.get(task.getId())));
    }

    /**
     * Reivindica uma tarefa pública (US07a).
     *
     * <p>A linha da tarefa é travada antes de qualquer decisão. Sem isso, dois filhos
     * clicando ao mesmo tempo leriam "sem vínculo" os dois e gravariam um vínculo cada,
     * e a tarefa teria dois donos. Com o travamento eles entram em fila: o segundo só lê
     * depois que o primeiro gravou, e aí encontra o vínculo já existente.</p>
     */
    @Transactional
    public MyTaskResponse claim(AuthenticatedUser child, UUID taskId) {
        Task task = taskRepository.findForUpdate(taskId, child.getFamilyId())
                .orElseThrow(TaskNotFoundException::new);

        if (!task.isActive()) {
            throw new TaskNotFoundException();
        }

        if (task.getType() != TaskType.PUBLIC) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Só tarefa pública precisa ser pega; a sua já é sua");
        }

        // Com a linha travada, esta resposta não envelhece entre a leitura e a gravação.
        if (assignmentRepository.existsByTaskId(taskId)) {
            throw new TaskAlreadyClaimedException();
        }

        TaskAssignment assignment =
                assignmentRepository.save(TaskAssignment.claimedBy(task, childEntity(child)));

        return MyTaskResponse.from(task, assignment);
    }

    /**
     * Registra a conclusão (US07).
     *
     * <p>Uma tarefa pública precisa ter sido pega antes: sem vínculo não há o que concluir,
     * e criar o vínculo aqui daria ao filho um jeito de pular a fila da reivindicação.</p>
     */
    @Transactional
    public MyTaskResponse complete(AuthenticatedUser child, UUID taskId) {
        Task task = taskRepository.findByIdAndFamilyId(taskId, child.getFamilyId())
                .orElseThrow(TaskNotFoundException::new);

        TaskAssignment assignment = assignmentRepository
                .findByTaskIdAndUserId(taskId, child.getUserId())
                .orElseThrow(() -> task.getType() == TaskType.PUBLIC
                        ? new BusinessException(HttpStatus.CONFLICT,
                                "Pegue a tarefa antes de concluí-la")
                        // Individual de um irmão: a mesma resposta de uma tarefa que não
                        // existe, para não revelar o que o pai dirigiu a outro filho.
                        : new TaskNotFoundException());

        if (!assignment.markCompleted()) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Esta tarefa já foi enviada para aprovação");
        }

        return MyTaskResponse.from(task, assignment);
    }

    private User childEntity(AuthenticatedUser child) {
        return userRepository
                .findByIdAndFamilyIdAndRole(child.getUserId(), child.getFamilyId(), UserRole.CHILD)
                .orElseThrow(() -> new IllegalStateException(
                        "Filho do token não existe: " + child.getUserId()));
    }
}
