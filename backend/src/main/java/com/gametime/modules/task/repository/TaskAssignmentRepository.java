package com.gametime.modules.task.repository;

import com.gametime.modules.task.entity.TaskAssignment;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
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
}
