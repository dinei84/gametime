package com.gametime.modules.task.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.CreateTaskRequest;
import com.gametime.modules.task.dto.TaskResponse;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.entity.TaskType;
import com.gametime.modules.task.repository.TaskAssignmentRepository;
import com.gametime.modules.task.repository.TaskRepository;
import com.gametime.modules.user.entity.Family;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.FamilyRepository;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import com.gametime.shared.exception.ChildNotFoundException;
import com.gametime.shared.response.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Regras de criação e listagem de tarefas (US05a, US05b). */
@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final FamilyRepository familyRepository;

    public TaskService(TaskRepository taskRepository,
                       TaskAssignmentRepository assignmentRepository,
                       UserRepository userRepository,
                       FamilyRepository familyRepository) {
        this.taskRepository = taskRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.familyRepository = familyRepository;
    }

    /**
     * Cria uma tarefa na família do pai autenticado (US05a, US05b).
     *
     * <p>A família vem do token. O filho de uma tarefa individual é procurado
     * <b>dentro</b> dessa família, então não existe caminho para apontar uma tarefa
     * ao filho de outra casa.</p>
     */
    @Transactional
    public TaskResponse create(AuthenticatedUser parent, CreateTaskRequest request) {
        validateTypeAndAssignee(request);

        Family family = familyRepository.findById(parent.getFamilyId())
                .orElseThrow(() -> new IllegalStateException(
                        "Família do token não existe: " + parent.getFamilyId()));

        User creator = userRepository.findById(parent.getUserId())
                .orElseThrow(() -> new IllegalStateException(
                        "Usuário do token não existe: " + parent.getUserId()));

        String title = request.title().trim();
        String description = request.description() == null || request.description().isBlank()
                ? null
                : request.description().trim();

        if (request.type() == TaskType.INDIVIDUAL) {
            User child = findChildInFamily(request.assigneeId(), parent.getFamilyId());

            Task task = taskRepository.save(Task.individualTask(
                    family, creator, title, description, request.category(), request.rewardMinutes()));

            // Uma tarefa individual sem vínculo seria invisível para todo mundo, inclusive
            // para o filho a quem ela se destina. As duas gravações são uma coisa só.
            TaskAssignment assignment =
                    assignmentRepository.save(TaskAssignment.forChild(task, child));

            return TaskResponse.from(task, assignment);
        }

        // PUBLIC nasce sem vínculo nenhum: é a ausência de vínculo que a mantém
        // disponível para todos os filhos — ver ADR-007.
        Task task = taskRepository.save(Task.publicTask(
                family, creator, title, description, request.category(), request.rewardMinutes()));

        return TaskResponse.from(task, null);
    }

    /**
     * Lista as tarefas da família do pai autenticado, da mais recente para a mais antiga.
     *
     * <p>Duas consultas, não uma por tarefa: a primeira traz a página de tarefas, a segunda
     * traz os vínculos de todas elas de uma vez. É o que mantém a listagem fora do N+1 que
     * o projeto proíbe.</p>
     */
    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> list(AuthenticatedUser parent, Pageable pageable) {
        Page<Task> tasks =
                taskRepository.findByFamilyIdOrderByCreatedAtDesc(parent.getFamilyId(), pageable);

        if (tasks.isEmpty()) {
            return PageResponse.of(tasks, task -> TaskResponse.from(task, null));
        }

        List<UUID> taskIds = tasks.getContent().stream().map(Task::getId).toList();

        // Nesta sprint uma tarefa tem no máximo um vínculo (ADR-007). Quando a tarefa em
        // grupo chegar, este Map vira um Map<UUID, List<...>> e a resposta passa a carregar
        // vários filhos — o resto desta consulta continua valendo.
        Map<UUID, TaskAssignment> byTask = assignmentRepository.findByTaskIdIn(taskIds).stream()
                .collect(Collectors.toMap(
                        assignment -> assignment.getTask().getId(),
                        Function.identity(),
                        (first, second) -> first));

        return PageResponse.of(tasks, task -> TaskResponse.from(task, byTask.get(task.getId())));
    }

    /**
     * Confere a regra que liga o tipo da tarefa ao filho indicado.
     *
     * <p>Diferente do {@code familyId}, que é ignorado quando aparece no corpo porque
     * seria uma tentativa de forjar, o {@code assigneeId} sobrando é erro honesto de quem
     * preencheu o formulário. Ignorá-lo em silêncio criaria uma tarefa pública para quem
     * pediu uma individual, e o pai só descobriria quando o filho errado a pegasse.</p>
     */
    private void validateTypeAndAssignee(CreateTaskRequest request) {
        if (request.type() == TaskType.GROUP) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Tarefa em grupo ainda não está disponível");
        }

        if (request.type() == TaskType.INDIVIDUAL && request.assigneeId() == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Tarefa individual exige escolher um filho");
        }

        if (request.type() == TaskType.PUBLIC && request.assigneeId() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST,
                    "Tarefa pública é de todos os filhos e não aceita um filho específico");
        }
    }

    private User findChildInFamily(UUID childId, UUID familyId) {
        return userRepository.findByIdAndFamilyIdAndRole(childId, familyId, UserRole.CHILD)
                .orElseThrow(ChildNotFoundException::new);
    }
}
