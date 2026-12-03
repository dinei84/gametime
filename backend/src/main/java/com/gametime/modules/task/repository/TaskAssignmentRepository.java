package com.gametime.modules.task.repository;

import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.TaskAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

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
}
