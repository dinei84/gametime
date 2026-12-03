package com.gametime.modules.task.repository;

import com.gametime.modules.task.entity.Task;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * Tarefas de uma família, da mais recente para a mais antiga (US05a, US05b).
     *
     * <p>Paginada por obrigação: a lista cresce sem limite enquanto a família usar o
     * sistema. Apoiada no índice {@code idx_task_family_id}.</p>
     */
    Page<Task> findByFamilyIdOrderByCreatedAtDesc(UUID familyId, Pageable pageable);
}
