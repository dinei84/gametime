package com.gametime.modules.user.repository;

import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** Login de PARENT e GUARDIAN. Apoiada no índice idx_users_email. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    /** Login de CHILD. Único globalmente — ver ADR-006. */
    Optional<User> findByUsername(String username);

    boolean existsByUsername(String username);

    /**
     * Lista os usuários de um papel dentro de uma família (US02).
     *
     * <p>O {@code familyId} é parte obrigatória da consulta, não um filtro opcional:
     * é ele que impede que uma família alcance os dados de outra.</p>
     */
    List<User> findByFamilyIdAndRoleOrderByNameAsc(UUID familyId, UserRole role);

    /**
     * Busca um usuário de um papel <b>dentro</b> de uma família (US05b).
     *
     * <p>A família entra na cláusula em vez de ser conferida depois de carregar o usuário.
     * A diferença importa: um pai que aponte uma tarefa para o filho de outra família
     * recebe "não encontrado", e não um objeto que o código precisaria lembrar de
     * validar.</p>
     */
    Optional<User> findByIdAndFamilyIdAndRole(UUID id, UUID familyId, UserRole role);
}
