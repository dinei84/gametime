package com.gametime.modules.task.entity;

import com.gametime.modules.user.entity.Family;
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
 * Uma tarefa criada pelo pai (US05a, US05b).
 *
 * <p>A tarefa pertence a uma família, não a um filho. Quem liga tarefa e filho é
 * {@link TaskAssignment}, e o momento em que esse vínculo nasce depende do tipo —
 * ver ADR-007.</p>
 */
@Entity
@Table(name = "task")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "family_id", nullable = false)
    private Family family;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    private User createdBy;

    @Column(name = "title", nullable = false, length = 150)
    private String title;

    @Column(name = "description")
    private String description;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "category", nullable = false, columnDefinition = "task_category")
    private TaskCategory category;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "type", nullable = false, columnDefinition = "task_type")
    private TaskType type;

    @Column(name = "reward_minutes", nullable = false)
    private int rewardMinutes;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected Task() {
        // exigido pelo JPA
    }

    private Task(Family family, User createdBy, String title, String description,
                 TaskCategory category, TaskType type, int rewardMinutes) {
        this.family = family;
        this.createdBy = createdBy;
        this.title = title;
        this.description = description;
        this.category = category;
        this.type = type;
        this.rewardMinutes = rewardMinutes;
    }

    /**
     * Tarefa aberta a todos os filhos da família (US05a).
     *
     * <p>Nasce sem nenhum vínculo. O primeiro filho a reivindicá-la cria o único vínculo
     * que ela terá — ver ADR-007.</p>
     */
    public static Task publicTask(Family family, User createdBy, String title, String description,
                                  TaskCategory category, int rewardMinutes) {
        return new Task(family, createdBy, title, description,
                category, TaskType.PUBLIC, rewardMinutes);
    }

    /**
     * Tarefa dirigida a um filho específico (US05b).
     *
     * <p>Quem cria o vínculo é a Service, com {@link TaskAssignment#forChild}, na mesma
     * transação: uma tarefa individual sem vínculo seria invisível para todo mundo.</p>
     */
    public static Task individualTask(Family family, User createdBy, String title, String description,
                                      TaskCategory category, int rewardMinutes) {
        return new Task(family, createdBy, title, description,
                category, TaskType.INDIVIDUAL, rewardMinutes);
    }

    public UUID getId() {
        return id;
    }

    public Family getFamily() {
        return family;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public TaskCategory getCategory() {
        return category;
    }

    public TaskType getType() {
        return type;
    }

    public int getRewardMinutes() {
        return rewardMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
