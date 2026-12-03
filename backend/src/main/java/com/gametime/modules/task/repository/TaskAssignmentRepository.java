package com.gametime.modules.task.repository;

import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.TaskAssignment;
import com.gametime.modules.user.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TaskAssignmentRepository extends JpaRepository<TaskAssignment, UUID> {

    /**
     * Vínculos de um lote de tarefas, com o filho já carregado.
     *
     * <p>Serve à listagem do pai: em vez de uma consulta por tarefa para descobrir de quem
     * ela é — o N+1 que o projeto proíbe —, a página inteira é resolvida em uma consulta
     * só. O {@code EntityGraph} evita um segundo N+1, o de carregar cada filho ao ler o
     * nome dele.</p>
     *
     * <p>Esta consulta não recebe {@code familyId} porque não escolhe as tarefas: ela
     * apenas completa um lote que já foi escopado por família por quem a chamou.</p>
     */
    @EntityGraph(attributePaths = "user")
    List<TaskAssignment> findByTaskIdIn(Collection<UUID> taskIds);

    /** Os vínculos de um filho específico dentro de um lote de tarefas (US06). */
    List<TaskAssignment> findByTaskIdInAndUserId(Collection<UUID> taskIds, UUID userId);

    /** O vínculo de um filho com uma tarefa, se existir (US07). */
    Optional<TaskAssignment> findByTaskIdAndUserId(UUID taskId, UUID userId);

    /**
     * Se alguém já está vinculado a esta tarefa (US07a).
     *
     * <p>Numa tarefa pública isto é a pergunta "já foi pega?", porque ela tem no máximo um
     * vínculo (ADR-007). Só pode ser chamada com a linha da tarefa já bloqueada, senão a
     * resposta envelhece entre a leitura e a gravação.</p>
     */
    boolean existsByTaskId(UUID taskId);

    /** Vínculos abertos de um filho, para a lista dele (US06). */
    List<TaskAssignment> findByUserIdAndStatusIn(UUID userId, Collection<AssignmentStatus> statuses);

    /**
     * A conclusão de uma tarefa que está num certo estado, com o filho carregado.
     *
     * <p>Uma tarefa tem no máximo uma conclusão nesta sprint (ADR-007). Quando a tarefa em
     * grupo chegar, isto vira uma lista e a revisão passa a escolher quais filhos
     * participaram.</p>
     */
    @EntityGraph(attributePaths = "user")
    Optional<TaskAssignment> findByTaskIdAndStatus(UUID taskId, AssignmentStatus status);

    /**
     * Registra a revisão numa instrução só, condicionada ao estado esperado (ADR-008).
     *
     * <p>Não lê para depois decidir: a decisão é o {@code AND a.status = :expectedStatus}.
     * Duas aprovações simultâneas da mesma conclusão disputam a mesma linha, e só uma delas
     * encontra o estado esperado — a outra recebe zero e a transação dela é abortada antes
     * de creditar qualquer coisa.</p>
     *
     * @return 1 quando revisou, 0 quando alguém já tinha revisado
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE TaskAssignment a
               SET a.status = :newStatus,
                   a.reviewedAt = :reviewedAt,
                   a.reviewedBy = :reviewer
             WHERE a.id = :assignmentId
               AND a.status = :expectedStatus
            """)
    int review(@Param("assignmentId") UUID assignmentId,
               @Param("expectedStatus") AssignmentStatus expectedStatus,
               @Param("newStatus") AssignmentStatus newStatus,
               @Param("reviewedAt") LocalDateTime reviewedAt,
               @Param("reviewer") User reviewer);
}
