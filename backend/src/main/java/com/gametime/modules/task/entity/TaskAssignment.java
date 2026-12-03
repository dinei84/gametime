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
