package com.gametime.modules.game.repository;

import com.gametime.modules.game.entity.BalanceTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface BalanceTransactionRepository extends JpaRepository<BalanceTransaction, UUID> {

    /**
     * Soma de todas as movimentações de um filho.
     *
     * <p>É o saldo recalculado do zero, e existe para que a promessa do ADR-004 seja
     * verificável: este número tem de ser igual a {@code users.balance_minutes}. Hoje quem
     * o usa é o teste de reconciliação; quando a US11 e a US12 entrarem, ele vira a base do
     * extrato.</p>
     */
    @Query("""
            SELECT COALESCE(SUM(t.amountMinutes), 0)
              FROM BalanceTransaction t
             WHERE t.user.id = :userId
            """)
    int sumBalanceOf(@Param("userId") UUID userId);

    long countByReferenceId(UUID referenceId);
}
