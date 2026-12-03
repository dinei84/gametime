package com.gametime.modules.task.service;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.task.dto.CreateTaskRequest;
import com.gametime.modules.task.dto.TaskResponse;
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
import com.gametime.modules.user.repository.FamilyRepository;
import com.gametime.modules.user.repository.UserRepository;
import com.gametime.shared.exception.BusinessException;
import com.gametime.shared.exception.ChildNotFoundException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("TaskService")
class TaskServiceTest {

    private final UUID parentFamilyId = UUID.randomUUID();
    private final UUID parentId = UUID.randomUUID();
    private final UUID childId = UUID.randomUUID();

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TaskAssignmentRepository assignmentRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private FamilyRepository familyRepository;

    @InjectMocks
    private TaskService taskService;

    @Test
    @DisplayName("binds the task to the family taken from the token, never from the payload")
    void bindsTheTaskToTheFamilyFromTheToken() {
        givenCreationSucceeds();

        taskService.create(parentPrincipal(), publicRequest());

        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(captor.capture());

        assertThat(captor.getValue().getFamily().getId()).isEqualTo(parentFamilyId);
        assertThat(captor.getValue().getCreatedBy().getId()).isEqualTo(parentId);
    }

    @Test
    @DisplayName("creates a public task with no assignment at all")
    void createsAPublicTaskWithoutAssignment() {
        givenCreationSucceeds();

        TaskResponse response = taskService.create(parentPrincipal(), publicRequest());

        // A ausência de vínculo é o que mantém a tarefa disponível para todos (ADR-007).
        assertThat(response.assignee()).isNull();
        assertThat(response.type()).isEqualTo(TaskType.PUBLIC);
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("creates an individual task together with the assignment of the chosen child")
    void createsAnIndividualTaskWithItsAssignment() {
        givenCreationSucceeds();

        TaskResponse response = taskService.create(parentPrincipal(), individualRequest(childId));

        ArgumentCaptor<TaskAssignment> captor = ArgumentCaptor.forClass(TaskAssignment.class);
        verify(assignmentRepository).save(captor.capture());

        assertThat(captor.getValue().getUser().getId()).isEqualTo(childId);
        assertThat(captor.getValue().getStatus()).isEqualTo(AssignmentStatus.AVAILABLE);
        assertThat(captor.getValue().getRewardMinutes()).isEqualTo(30);
        assertThat(response.assignee().id()).isEqualTo(childId);
    }

    @Test
    @DisplayName("looks the child up inside the token's family, not by id alone")
    void looksTheChildUpInsideTheFamily() {
        givenCreationSucceeds();

        taskService.create(parentPrincipal(), individualRequest(childId));

        // Se a busca ignorasse a família, um pai poderia apontar uma tarefa para o filho
        // de outra casa e o banco aceitaria.
        verify(userRepository).findByIdAndFamilyIdAndRole(childId, parentFamilyId, UserRole.CHILD);
    }

    @Test
    @DisplayName("rejects a child from another family without creating anything")
    void rejectsAChildFromAnotherFamily() {
        givenCreationSucceeds();
        when(userRepository.findByIdAndFamilyIdAndRole(any(), any(), any()))
                .thenReturn(Optional.empty());

        assertThatExceptionOfType(ChildNotFoundException.class)
                .isThrownBy(() -> taskService.create(parentPrincipal(), individualRequest(childId)));

        verify(taskRepository, never()).save(any());
        verify(assignmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("rejects an individual task with no child chosen")
    void rejectsAnIndividualTaskWithoutChild() {
        givenCreationSucceeds();

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> taskService.create(parentPrincipal(), individualRequest(null)))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(taskRepository, never()).save(any());
    }

    @Test
    @DisplayName("rejects a public task that carries a child instead of silently dropping it")
    void rejectsAPublicTaskWithAChild() {
        givenCreationSucceeds();

        CreateTaskRequest request = new CreateTaskRequest(
                "Lavar a louça", null, TaskCategory.CHORES, TaskType.PUBLIC, 30, childId);

        // Ignorar o campo criaria uma tarefa pública para quem pediu uma individual, e o
        // pai só descobriria quando o filho errado a pegasse.
        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> taskService.create(parentPrincipal(), request));

        verify(taskRepository, never()).save(any());
    }

    @Test
    @DisplayName("refuses a GROUP task while the rules for it have not been decided")
    void refusesAGroupTask() {
        givenCreationSucceeds();

        CreateTaskRequest request = new CreateTaskRequest(
                "Arrumar a sala", null, TaskCategory.CHORES, TaskType.GROUP, 30, null);

        assertThatExceptionOfType(BusinessException.class)
                .isThrownBy(() -> taskService.create(parentPrincipal(), request))
                .satisfies(error -> assertThat(error.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST));

        verify(taskRepository, never()).save(any());
    }

    @Test
    @DisplayName("trims the title and turns a blank description into null")
    void trimsTheTitleAndBlanksTheDescription() {
        givenCreationSucceeds();

        CreateTaskRequest request = new CreateTaskRequest(
                "   Lavar a louça   ", "   ", TaskCategory.CHORES, TaskType.PUBLIC, 30, null);

        TaskResponse response = taskService.create(parentPrincipal(), request);

        assertThat(response.title()).isEqualTo("Lavar a louça");
        assertThat(response.description()).isNull();
    }

    @Test
    @DisplayName("scopes the listing by the family in the token")
    void scopesTheListingByFamily() {
        when(taskRepository.findByFamilyIdOrderByCreatedAtDesc(any(), any()))
                .thenReturn(Page.empty());

        taskService.list(parentPrincipal(), PageRequest.of(0, 20));

        verify(taskRepository).findByFamilyIdOrderByCreatedAtDesc(
                org.mockito.ArgumentMatchers.eq(parentFamilyId), any(Pageable.class));
    }

    @Test
    @DisplayName("resolves the assignments of a whole page in a single query")
    void resolvesAssignmentsInASingleQuery() {
        Task individual = individualTaskEntity();
        Task openPublic = publicTaskEntity();
        when(taskRepository.findByFamilyIdOrderByCreatedAtDesc(any(), any()))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(
                        List.of(individual, openPublic)));
        when(assignmentRepository.findByTaskIdIn(anyList()))
                .thenReturn(List.of(TaskAssignment.forChild(individual, childEntity())));

        var page = taskService.list(parentPrincipal(), PageRequest.of(0, 20));

        // Uma consulta para os vínculos da página inteira, não uma por tarefa.
        verify(assignmentRepository).findByTaskIdIn(anyList());
        assertThat(page.content()).hasSize(2);
        assertThat(page.content().get(0).assignee().id()).isEqualTo(childId);
        assertThat(page.content().get(1).assignee()).isNull();
    }

    @Test
    @DisplayName("does not query assignments when the page is empty")
    void skipsTheAssignmentQueryOnAnEmptyPage() {
        when(taskRepository.findByFamilyIdOrderByCreatedAtDesc(any(), any()))
                .thenReturn(Page.empty());

        taskService.list(parentPrincipal(), PageRequest.of(0, 20));

        verify(assignmentRepository, never()).findByTaskIdIn(anyList());
    }

    private void givenCreationSucceeds() {
        when(familyRepository.findById(parentFamilyId)).thenReturn(Optional.of(family()));
        when(userRepository.findById(parentId)).thenReturn(Optional.of(parentEntity()));
        when(userRepository.findByIdAndFamilyIdAndRole(childId, parentFamilyId, UserRole.CHILD))
                .thenReturn(Optional.of(childEntity()));
        when(taskRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(assignmentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private CreateTaskRequest publicRequest() {
        return new CreateTaskRequest(
                "Lavar a louça", "Depois do jantar", TaskCategory.CHORES, TaskType.PUBLIC, 30, null);
    }

    private CreateTaskRequest individualRequest(UUID assigneeId) {
        return new CreateTaskRequest(
                "Ler um capítulo", null, TaskCategory.READING, TaskType.INDIVIDUAL, 30, assigneeId);
    }

    private Task publicTaskEntity() {
        Task task = Task.publicTask(family(), parentEntity(), "Lavar a louça", null,
                TaskCategory.CHORES, 30);
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
        return task;
    }

    private Task individualTaskEntity() {
        Task task = Task.individualTask(family(), parentEntity(), "Ler um capítulo", null,
                TaskCategory.READING, 30);
        ReflectionTestUtils.setField(task, "id", UUID.randomUUID());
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
        ReflectionTestUtils.setField(child, "id", childId);
        return child;
    }

    private Family family() {
        Family family = new Family("Família Silva");
        ReflectionTestUtils.setField(family, "id", parentFamilyId);
        return family;
    }
}
