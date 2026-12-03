package com.gametime.modules.task.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.game.service.BalanceService;
import com.gametime.modules.task.dto.TaskReviewResponse;
import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.entity.TaskCategory;
import com.gametime.modules.task.repository.TaskAssignmentRepository;
import com.gametime.modules.task.repository.TaskRepository;
import com.gametime.modules.user.entity.Family;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import com.gametime.shared.exception.TaskNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskReviewService")
class TaskReviewServiceTest {

    private static final int REWARD = 45;

    private final UUID familyId = UUID.randomUUID();
    private final UUID parentId = UUID.randomUUID();
    private final UUID taskId = UUID.randomUUID();
    private final UUID assignmentId = UUID.randomUUID();

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskAssignmentRepository assignmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private BalanceService balanceService;

    @InjectMocks
    private TaskReviewService taskReviewService;

    @Test
    @DisplayName("takes the review before crediting, never the other way around")
    void takesTheReviewBeforeCrediting() {
        givenPendingAssignment();

        taskReviewService.approve(parentPrincipal(), taskId);

        // Creditar antes de garantir a revisão abriria a janela do clique duplo: as duas
        // requisições creditariam e só depois descobririam que uma delas não devia.
        InOrder order = inOrder(assignmentRepository, balanceService);
        order.verify(assignmentRepository).review(eq(assignmentId),
                eq(AssignmentStatus.PENDING_APPROVAL), eq(AssignmentStatus.APPROVED),
                any(), any());
        order.verify(balanceService).creditTaskReward(any(), anyInt(), any(), anyString(), any());
    }

    @Test
    @DisplayName("credits exactly the reward agreed on the assignment")
    void creditsTheAgreedReward() {
        givenPendingAssignment();

        TaskReviewResponse response = taskReviewService.approve(parentPrincipal(), taskId);

        verify(balanceService).creditTaskReward(
                any(), eq(REWARD), eq(assignmentId), eq("Ler um capítulo"), any());
        assertThat(response.creditedMinutes()).isEqualTo(REWARD);
        assertThat(response.status()).isEqualTo(AssignmentStatus.APPROVED);
        assertThat(response.balanceMinutes()).isEqualTo(REWARD);
    }

    @Test
    @DisplayName("credits nothing when another request already reviewed")
    void creditsNothingWhenAlreadyReviewed() {
        givenPendingAssignment();
        when(assignmentRepository.review(any(), any(), any(), any(), any())).thenReturn(0);

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> taskReviewService.approve(parentPrincipal(), taskId))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verifyNoInteractions(balanceService);
    }

    @Test
    @DisplayName("rejecting leaves no trace in the ledger")
    void rejectingLeavesNoLedgerTrace() {
        givenPendingAssignment();

        TaskReviewResponse response = taskReviewService.reject(parentPrincipal(), taskId);

        assertThat(response.status()).isEqualTo(AssignmentStatus.REJECTED);
        assertThat(response.creditedMinutes()).isZero();
        verifyNoInteractions(balanceService);
    }

    @Test
    @DisplayName("rejecting still records who reviewed and when")
    void rejectingRecordsTheReviewer() {
        givenPendingAssignment();

        taskReviewService.reject(parentPrincipal(), taskId);

        verify(assignmentRepository).review(eq(assignmentId),
                eq(AssignmentStatus.PENDING_APPROVAL), eq(AssignmentStatus.REJECTED),
                any(), any());
    }

    @Test
    @DisplayName("refuses a task that is not waiting for approval")
    void refusesATaskNotWaitingForApproval() {
        when(taskRepository.findByIdAndFamilyId(taskId, familyId))
                .thenReturn(Optional.of(taskEntity()));
        when(assignmentRepository.findByTaskIdAndStatus(taskId, AssignmentStatus.PENDING_APPROVAL))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> taskReviewService.approve(parentPrincipal(), taskId))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verify(assignmentRepository, never()).review(any(), any(), any(), any(), any());
        verifyNoInteractions(balanceService);
    }

    @Test
    @DisplayName("refuses a task of another family, as not found")
    void refusesATaskOfAnotherFamily() {
        when(taskRepository.findByIdAndFamilyId(any(), any())).thenReturn(Optional.empty());

        assertThatExceptionOfType(TaskNotFoundException.class)
                .isThrownBy(() -> taskReviewService.approve(parentPrincipal(), taskId));

        verifyNoInteractions(balanceService);
    }

    @Test
    @DisplayName("looks the task up inside the reviewer's family, not by id alone")
    void looksTheTaskUpInsideTheFamily() {
        givenPendingAssignment();

        taskReviewService.approve(parentPrincipal(), taskId);

        verify(taskRepository).findByIdAndFamilyId(taskId, familyId);
    }

    private void givenPendingAssignment() {
        Task task = taskEntity();
        TaskAssignment assignment = TaskAssignment.forChild(task, childEntity());
        assignment.markCompleted();
        ReflectionTestUtils.setField(assignment, "id", assignmentId);

        when(taskRepository.findByIdAndFamilyId(taskId, familyId)).thenReturn(Optional.of(task));
        when(assignmentRepository.findByTaskIdAndStatus(taskId, AssignmentStatus.PENDING_APPROVAL))
                .thenReturn(Optional.of(assignment));
        when(assignmentRepository.review(any(), any(), any(), any(), any())).thenReturn(1);
        when(userRepository.findById(parentId)).thenReturn(Optional.of(parentEntity()));
        when(balanceService.creditTaskReward(any(), anyInt(), any(), anyString(), any()))
                .thenReturn(REWARD);
    }

    private Task taskEntity() {
        Task task = Task.individualTask(family(), parentEntity(), "Ler um capítulo", null,
                TaskCategory.READING, REWARD);
        ReflectionTestUtils.setField(task, "id", taskId);
        return task;
    }

    private AuthenticatedUser parentPrincipal() {
        return new AuthenticatedUser(parentEntity());
    }

    private User parentEntity() {
        User parent = User.withEmail(family(), "Dinei", "dinei@example.com",
                "$2a$12$hash-ficticio", UserRole.PARENT);
        ReflectionTestUtils.setField(parent, "id", parentId);
        return parent;
    }

    private User childEntity() {
        User child = User.child(family(), "Pedro", "pedro", "$2a$12$hash-ficticio",
                LocalDate.of(2016, 5, 10));
        ReflectionTestUtils.setField(child, "id", UUID.randomUUID());
        return child;
    }

    private Family family() {
        Family family = new Family("Família Silva");
        ReflectionTestUtils.setField(family, "id", familyId);
        return family;
    }
}
