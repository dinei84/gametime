package com.gametime.modules.task.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.game.service.BalanceService;
import com.gametime.modules.task.dto.TaskReviewResponse;
import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.repository.TaskAssignmentRepository;
import com.gametime.modules.task.repository.TaskRepository;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import com.gametime.shared.exception.TaskNotFoundException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Aprovação e rejeição de tarefas concluídas (US08).
 *
 * <p>Aprovar move dinheiro. As três escritas — status da conclusão, saldo do filho e linha
 * do ledger — acontecem na mesma transação, e a primeira delas é condicional (ADR-008):
 * se outra requisição já revisou, esta não credita nada.</p>
 */
@Service
public class TaskReviewService {

    private final TaskRepository taskRepository;
    private final TaskAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final BalanceService balanceService;

    public TaskReviewService(TaskRepository taskRepository,
                             TaskAssignmentRepository assignmentRepository,
                             UserRepository userRepository,
                             BalanceService balanceService) {
        this.taskRepository = taskRepository;
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.balanceService = balanceService;
    }

    /** Aprova e credita o saldo do filho imediatamente (US08). */
    @Transactional
    public TaskReviewResponse approve(AuthenticatedUser reviewer, UUID taskId) {
        Task task = findTaskInFamily(reviewer, taskId);
        TaskAssignment assignment = findPendingAssignment(taskId);
        User reviewerEntity = reviewerEntity(reviewer);

        takeReview(assignment, AssignmentStatus.APPROVED, reviewerEntity);

        // A partir daqui a revisão é nossa: nenhuma outra requisição vai passar pela
        // condição acima, então creditar aqui credita exatamente uma vez.
        int balance = balanceService.creditTaskReward(
                assignment.getUser(),
                assignment.getRewardMinutes(),
                assignment.getId(),
                task.getTitle(),
                reviewerEntity);

        return TaskReviewResponse.of(task, assignment, AssignmentStatus.APPROVED,
                assignment.getRewardMinutes(), balance);
    }

    /** Rejeita sem creditar nada (US08). */
    @Transactional
    public TaskReviewResponse reject(AuthenticatedUser reviewer, UUID taskId) {
        Task task = findTaskInFamily(reviewer, taskId);
        TaskAssignment assignment = findPendingAssignment(taskId);

        takeReview(assignment, AssignmentStatus.REJECTED, reviewerEntity(reviewer));

        // Nenhuma chamada ao BalanceService: uma rejeição não deixa rastro no ledger,
        // porque nada se moveu.
        return TaskReviewResponse.of(task, assignment, AssignmentStatus.REJECTED,
                0, assignment.getUser().getBalanceMinutes());
    }

    /**
     * Toma a revisão para si, ou desiste.
     *
     * <p>É aqui que o clique duplo morre: a instrução só altera a linha se ela ainda
     * estiver {@code PENDING_APPROVAL}, e quem chegar depois recebe zero.</p>
     */
    private void takeReview(TaskAssignment assignment, AssignmentStatus newStatus, User reviewer) {
        int reviewed = assignmentRepository.review(
                assignment.getId(),
                AssignmentStatus.PENDING_APPROVAL,
                newStatus,
                LocalDateTime.now(),
                reviewer);

        if (reviewed == 0) {
            throw new BusinessException(HttpStatus.CONFLICT,
                    "Esta tarefa já foi revisada");
        }
    }

    private Task findTaskInFamily(AuthenticatedUser reviewer, UUID taskId) {
        return taskRepository.findByIdAndFamilyId(taskId, reviewer.getFamilyId())
                .orElseThrow(TaskNotFoundException::new);
    }

    private TaskAssignment findPendingAssignment(UUID taskId) {
        return assignmentRepository
                .findByTaskIdAndStatus(taskId, AssignmentStatus.PENDING_APPROVAL)
                .orElseThrow(() -> new BusinessException(HttpStatus.CONFLICT,
                        "Esta tarefa não está aguardando aprovação"));
    }

    private User reviewerEntity(AuthenticatedUser reviewer) {
        return userRepository.findById(reviewer.getUserId())
                .orElseThrow(() -> new IllegalStateException(
                        "Usuário do token não existe: " + reviewer.getUserId()));
    }
}
