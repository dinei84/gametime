package com.gametime.modules.game.entity;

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
 * Uma linha do ledger de saldo (ADR-004).
 *
 * <p>Esta tabela é <b>append-only</b>: nunca se atualiza nem se apaga uma linha dela. Por
 * isso a entidade não tem nenhum método que mude estado, só fábricas e leitores — o que o
 * código não oferece, ninguém usa por engano.</p>
 *
 * <p>{@code amountMinutes} positivo é crédito e negativo é débito. Somar todas as linhas de
 * um filho tem de dar exatamente o {@code balance_minutes} dele; é essa igualdade que torna
 * o saldo recuperável, e ela está sob teste.</p>
 */
@Entity
@Table(name = "balance_transaction")
public class BalanceTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false, updatable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "type", nullable = false, updatable = false, columnDefinition = "transaction_type")
    private TransactionType type;

    @Column(name = "amount_minutes", nullable = false, updatable = false)
    private int amountMinutes;

    @Column(name = "description", length = 255, updatable = false)
    private String description;

    /** O que originou a movimentação: a conclusão aprovada, a sessão de jogo, o ajuste. */
    @Column(name = "reference_id", updatable = false)
    private UUID referenceId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false, updatable = false)
    private User createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    protected BalanceTransaction() {
        // exigido pelo JPA
    }

    private BalanceTransaction(User user, TransactionType type, int amountMinutes,
                               String description, UUID referenceId, User createdBy) {
        this.user = user;
        this.type = type;
        this.amountMinutes = amountMinutes;
        this.description = description;
        this.referenceId = referenceId;
        this.createdBy = createdBy;
    }

    /**
     * Crédito pela aprovação de uma tarefa (US08).
     *
     * <p>{@code referenceId} aponta para a <b>conclusão</b>, não para a tarefa: uma tarefa
     * pode render minutos a mais de um filho, mas cada linha do ledger nasce de uma
     * conclusão específica.</p>
     */
    public static BalanceTransaction taskReward(User child, int minutes, UUID assignmentId,
                                                String taskTitle, User reviewer) {
        return new BalanceTransaction(child, TransactionType.TASK_REWARD, minutes,
                "Tarefa aprovada: " + taskTitle, assignmentId, reviewer);
    }

    public UUID getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public TransactionType getType() {
        return type;
    }

    public int getAmountMinutes() {
        return amountMinutes;
    }

    public String getDescription() {
        return description;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public User getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
