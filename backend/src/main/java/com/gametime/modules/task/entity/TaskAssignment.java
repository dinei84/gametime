package com.gametime.modules.task.entity;

import com.gametime.modules.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * O vínculo entre uma tarefa e um filho, com o estado individual dele naquela tarefa.
 *
 * <p>Quando esta linha nasce depende do tipo da tarefa, e essa é a decisão do ADR-007:
 * uma tarefa {@code INDIVIDUAL} já nasce com o vínculo, {@code AVAILABLE}; uma
 * {@code PUBLIC} só ganha vínculo quando um filho age sobre ela. A <b>ausência</b> de
 * vínculo é o que torna uma tarefa pública disponível, e é por isso que ela some para os
 * demais assim que o primeiro filho a pega.</p>
 *
 * <p>A recompensa é copiada da tarefa em vez de lida dela a cada consulta. Isso não é
 * duplicação acidental: é o valor combinado no momento do vínculo. Se o pai editar a tarefa
 * depois, quem já estava trabalhando nela não perde o que tinha sido prometido — e no tipo
 * {@code GROUP} o valor é mesmo por filho.</p>
 */
@Entity
@Table(name = "task_assignment")
public class TaskAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false)
    private Task task;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "reward_minutes", nullable = false)
    private int rewardMinutes;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "status", nullable = false, columnDefinition = "assignment_status")
    private AssignmentStatus status;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(name = "rejection_comment")
    private String rejectionComment;

    protected TaskAssignment() {
        // exigido pelo JPA
    }

    private TaskAssignment(Task task, User user, int rewardMinutes, AssignmentStatus status) {
        this.task = task;
        this.user = user;
        this.rewardMinutes = rewardMinutes;
        this.status = status;
    }

    /**
     * Vínculo de uma tarefa individual, criado junto com a tarefa (US05b).
     *
     * <p>Nasce em {@code AVAILABLE}: o filho já sabe que a tarefa é dele, mas ainda não
     * começou.</p>
     */
    public static TaskAssignment forChild(Task task, User child) {
        return new TaskAssignment(task, child, task.getRewardMinutes(), AssignmentStatus.AVAILABLE);
    }

    /**
     * Vínculo criado quando um filho reivindica uma tarefa pública (US07a).
     *
     * <p>Nasce já em {@code IN_PROGRESS}, e não em {@code AVAILABLE}: a existência desta
     * linha é o que tira a tarefa da lista dos outros filhos, então um estado intermediário
     * em que ela existe sem ninguém estar trabalhando seria um estado sem significado.</p>
     */
    public static TaskAssignment claimedBy(Task task, User child) {
        return new TaskAssignment(task, child, task.getRewardMinutes(), AssignmentStatus.IN_PROGRESS);
    }

    /**
     * Registra a conclusão pelo filho (US07): a tarefa passa a aguardar a revisão do pai.
     *
     * <p>Só vale a partir de {@code AVAILABLE} ou {@code IN_PROGRESS}. Chamar de novo quando
     * já está pendente devolve {@code false}, e é assim que o "não pode concluir duas vezes"
     * do critério de aceitação é garantido no próprio objeto, e não só na Service.</p>
     */
    public boolean markCompleted() {
        if (status != AssignmentStatus.AVAILABLE && status != AssignmentStatus.IN_PROGRESS) {
            return false;
        }
        status = AssignmentStatus.PENDING_APPROVAL;
        completedAt = LocalDateTime.now();
        return true;
    }

    /** Se o filho ainda pode agir sobre este vínculo — ou seja, se ele não foi revisado. */
    public boolean isOpen() {
        return status == AssignmentStatus.AVAILABLE || status == AssignmentStatus.IN_PROGRESS;
    }

    public UUID getId() {
        return id;
    }

    public Task getTask() {
        return task;
    }

    public User getUser() {
        return user;
    }

    public int getRewardMinutes() {
        return rewardMinutes;
    }

    public AssignmentStatus getStatus() {
        return status;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public String getRejectionComment() {
        return rejectionComment;
    }
}
