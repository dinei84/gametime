package com.gametime.modules.task.repository;

import com.gametime.modules.task.entity.AssignmentStatus;
import com.gametime.modules.task.entity.Task;
import com.gametime.modules.task.entity.TaskType;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * Tarefas de uma família, da mais recente para a mais antiga (US05a, US05b).
     *
     * <p>Paginada por obrigação: a lista cresce sem limite enquanto a família usar o
     * sistema. Apoiada no índice {@code idx_task_family_id}.</p>
     */
    Page<Task> findByFamilyIdOrderByCreatedAtDesc(UUID familyId, Pageable pageable);

    /**
     * O que um filho pode fazer agora (US06).
     *
     * <p>São duas coisas diferentes numa lista só:</p>
     * <ul>
     *   <li>tarefas públicas da família que <b>ninguém</b> pegou — a ausência de vínculo é
     *       o que as mantém disponíveis (ADR-007);</li>
     *   <li>tarefas em que <b>este</b> filho tem um vínculo ainda aberto, seja a individual
     *       que o pai dirigiu a ele, seja a pública que ele já reivindicou.</li>
     * </ul>
     *
     * <p>O que fica de fora cai por consequência, não por filtro extra: a pública que outro
     * irmão pegou tem vínculo e não é dele; a individual de um irmão tem vínculo e não é
     * dele; e o que já foi concluído ou revisado não está entre os status abertos.</p>
     */
    @Query("""
            SELECT t FROM Task t
            WHERE t.family.id = :familyId
              AND t.active = true
              AND (
                    (t.type = :publicType
                      AND NOT EXISTS (SELECT 1 FROM TaskAssignment a WHERE a.task = t))
                 OR EXISTS (SELECT 1 FROM TaskAssignment a
                            WHERE a.task = t AND a.user.id = :childId AND a.status IN :openStatuses)
              )
            ORDER BY t.createdAt DESC
            """)
    Page<Task> findOpenForChild(@Param("familyId") UUID familyId,
                                @Param("childId") UUID childId,
                                @Param("publicType") TaskType publicType,
                                @Param("openStatuses") Collection<AssignmentStatus> openStatuses,
                                Pageable pageable);

    /**
     * Carrega a tarefa com a linha travada no banco, para reivindicação (US07a).
     *
     * <p>{@code PESSIMISTIC_WRITE} vira um {@code SELECT … FOR UPDATE}: dois filhos clicando
     * ao mesmo tempo entram em fila aqui. O segundo só prossegue depois que o primeiro
     * gravou, e então enxerga o vínculo que o primeiro criou — em vez de os dois lerem
     * "disponível" e gravarem cada um o seu.</p>
     *
     * <p>A família entra na cláusula para que uma tarefa de outra casa não seja sequer
     * travada, muito menos lida.</p>
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Task t WHERE t.id = :taskId AND t.family.id = :familyId")
    Optional<Task> findForUpdate(@Param("taskId") UUID taskId, @Param("familyId") UUID familyId);

    /** A tarefa dentro da família de quem pede, sem travar nada. */
    Optional<Task> findByIdAndFamilyId(UUID id, UUID familyId);
}
