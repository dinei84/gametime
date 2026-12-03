package com.gametime.modules.task.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.MyTaskResponse;
import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.task.entity.TaskCategory;
import com.gametime.modules.task.entity.TaskType;
import com.gametime.modules.task.repository.TaskAssignmentRepository;
import com.gametime.modules.task.repository.TaskRepository;
import com.gametime.modules.user.entity.Family;
import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import com.gametime.shared.exception.TaskAlreadyClaimedException;
import com.gametime.shared.exception.TaskNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ChildTaskService")
class ChildTaskServiceTest {

    private final UUID familyId = UUID.randomUUID();
    private final UUID childId = UUID.randomUUID();
    private final UUID taskId = UUID.randomUUID();

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskAssignmentRepository assignmentRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private ChildTaskService childTaskService;

    @Test
    @DisplayName("locks the task row before deciding whether it is still free")
    void locksTheTaskBeforeDeciding() {
        Task task = publicTask();
        givenClaimSucceeds(task);

        childTaskService.claim(childPrincipal(), taskId);

        // A ordem é a regra inteira: ler sem travar deixaria dois filhos lendo
        // "disponível" ao mesmo tempo e gravando um vínculo cada.
        InOrder order = inOrder(taskRepository, assignmentRepository);
        order.verify(taskRepository).findForUpdate(taskId, familyId);
        order.verify(assignmentRepository).existsByTaskId(taskId);
        order.verify(assignmentRepository).save(any());
    }

    @Test
    @DisplayName("creates the claim already in progress, not available")
    void createsTheClaimInProgress() {
        Task task = publicTask();
        givenClaimSucceeds(task);

        MyTaskResponse response = childTaskService.claim(childPrincipal(), taskId);

        ArgumentCaptor<TaskAssignment> captor = ArgumentCaptor.forClass(TaskAssignment.class);
        verify(assignmentRepository).save(captor.capture());

        assertThat(captor.getValue().getStatus()).isEqualTo(AssignmentStatus.IN_PROGRESS);
        assertThat(captor.getValue().getUser().getId()).isEqualTo(childId);
        assertThat(response.status()).isEqualTo(AssignmentStatus.IN_PROGRESS);
    }

    @Test
    @DisplayName("refuses to claim a task someone else already took")
    void refusesToClaimATakenTask() {
        Task task = publicTask();
        givenClaimSucceeds(task);
        when(assignmentRepository.existsByTaskId(taskId)).thenReturn(true);

        assertThatExceptionOfType(TaskAlreadyClaimedException.class)
                .isThrownBy(() -> childTaskService.claim(childPrincipal(), taskId));

        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("refuses to claim a task of another family, as not found")
    void refusesToClaimATaskOfAnotherFamily() {
        when(taskRepository.findForUpdate(any(), any())).thenReturn(Optional.empty());

        assertThatExceptionOfType(TaskNotFoundException.class)
                .isThrownBy(() -> childTaskService.claim(childPrincipal(), taskId));
    }

    @Test
    @DisplayName("refuses to claim an individual task, which already has an owner")
    void refusesToClaimAnIndividualTask() {
        Task task = individualTask();
        givenClaimSucceeds(task);

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> childTaskService.claim(childPrincipal(), taskId))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("sends a completed task to approval and stamps the time")
    void completesATask() {
        Task task = individualTask();
        TaskAssignment assignment = TaskAssignment.forChild(task, childEntity());
        givenCompletionFinds(task, assignment);

        MyTaskResponse response = childTaskService.complete(childPrincipal(), taskId);

        assertThat(assignment.getStatus()).isEqualTo(AssignmentStatus.PENDING_APPROVAL);
        assertThat(assignment.getCompletedAt()).isNotNull();
        assertThat(response.status()).isEqualTo(AssignmentStatus.PENDING_APPROVAL);
    }

    @Test
    @DisplayName("refuses to complete the same task twice while it waits for approval")
    void refusesToCompleteTwice() {
        Task task = individualTask();
        TaskAssignment assignment = TaskAssignment.forChild(task, childEntity());
        assignment.markCompleted();
        givenCompletionFinds(task, assignment);

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> childTaskService.complete(childPrincipal(), taskId))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    @DisplayName("refuses to complete a public task that was never claimed")
    void refusesToCompleteAnUnclaimedPublicTask() {
        Task task = publicTask();
        when(taskRepository.findByIdAndFamilyId(taskId, familyId)).thenReturn(Optional.of(task));
        when(assignmentRepository.findByTaskIdAndUserId(taskId, childId))
                .thenReturn(Optional.empty());

        // Criar o vínculo aqui daria ao filho um jeito de pular a fila da reivindicação.
        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> childTaskService.complete(childPrincipal(), taskId))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.CONFLICT));

        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("answers 'not found' for a sibling's individual task, revealing nothing")
    void hidesASiblingsIndividualTask() {
        Task task = individualTask();
        when(taskRepository.findByIdAndFamilyId(taskId, familyId)).thenReturn(Optional.of(task));
        when(assignmentRepository.findByTaskIdAndUserId(taskId, childId))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(TaskNotFoundException.class)
                .isThrownBy(() -> childTaskService.complete(childPrincipal(), taskId));
    }

    @Test
    @DisplayName("asks the database only for what this child can act on")
    void scopesTheListingByFamilyAndChild() {
        when(taskRepository.findOpenForChild(any(), any(), any(), any(), any()))
                .thenReturn(org.springframework.data.domain.Page.empty());

        childTaskService.listOpenTasks(childPrincipal(), PageRequest.of(0, 20));

        verify(taskRepository).findOpenForChild(
                eq(familyId), eq(childId), eq(TaskType.PUBLIC),
                eq(java.util.Set.of(AssignmentStatus.AVAILABLE, AssignmentStatus.IN_PROGRESS)),
                any());
    }

    @Test
    @DisplayName("reports an unclaimed public task with no status at all")
    void reportsAnUnclaimedPublicTaskWithoutStatus() {
        Task openPublic = publicTask();
        when(taskRepository.findOpenForChild(any(), any(), any(), any(), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(openPublic)));
        when(assignmentRepository.findByTaskIdInAndUserId(any(), eq(childId)))
                .thenReturn(List.of());

        var page = childTaskService.listOpenTasks(childPrincipal(), PageRequest.of(0, 20));

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).status()).isNull();
    }

    private void givenClaimSucceeds(Task task) {
        when(taskRepository.findForUpdate(taskId, familyId)).thenReturn(Optional.of(task));
        when(assignmentRepository.existsByTaskId(taskId)).thenReturn(false);
        when(userRepository.findByIdAndFamilyIdAndRole(childId, familyId, UserRole.CHILD))
                .thenReturn(Optional.of(childEntity()));
        when(assignmentRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private void givenCompletionFinds(Task task, TaskAssignment assignment) {
        when(taskRepository.findByIdAndFamilyId(taskId, familyId)).thenReturn(Optional.of(task));
        when(assignmentRepository.findByTaskIdAndUserId(taskId, childId))
                .thenReturn(Optional.of(assignment));
    }

    private Task publicTask() {
        Task task = Task.publicTask(family(), parentEntity(), "Lavar a louça", null,
                TaskCategory.CHORES, 30);
        ReflectionTestUtils.setField(task, "id", taskId);
        return task;
    }

    private Task individualTask() {
        Task task = Task.individualTask(family(), parentEntity(), "Ler um capítulo", null,
                TaskCategory.READING, 45);
        ReflectionTestUtils.setField(task, "id", taskId);
        return task;
    }

    private AuthenticatedUser childPrincipal() {
        return new AuthenticatedUser(childEntity());
    }

    private User childEntity() {
        User child = User.child(family(), "Pedro", "pedro", "$2a$12$hash-ficticio",
                LocalDate.of(2016, 5, 10));
        ReflectionTestUtils.setField(child, "id", childId);
        return child;
    }

    private User parentEntity() {
        User parent = User.withEmail(family(), "Dinei", "dinei@example.com",
                "$2a$12$hash-ficticio", UserRole.PARENT);
        ReflectionTestUtils.setField(parent, "id", UUID.randomUUID());
        return parent;
    }

    private Family family() {
        Family family = new Family("Família Silva");
        ReflectionTestUtils.setField(family, "id", familyId);
        return family;
    }
}
