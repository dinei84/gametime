package com.gametime.modules.user.repository;

import com.gametime.modules.user.entity.User;
import com.gametime.modules.user.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    /**
     * Soma um valor ao saldo de um usuário, numa instrução só (ADR-008).
     *
     * <p>O banco calcula {@code balance_minutes + :delta} sobre o valor corrente da linha,
     * então duas aprovações simultâneas do mesmo filho somam as duas. Carregar o usuário,
     * somar em memória e gravar perderia uma das duas.</p>
     *
     * <p>A condição {@code >= 0} é a regra "o saldo nunca vai abaixo de zero" no único
     * lugar onde ela não pode ser contornada: dentro da instrução que muda o saldo. O
     * CHECK {@code chk_balance_non_negative} continua sendo a garantia final.</p>
     *
     * @return 1 quando creditou, 0 quando o saldo ficaria negativo
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE User u
               SET u.balanceMinutes = u.balanceMinutes + :delta
             WHERE u.id = :userId
               AND u.balanceMinutes + :delta >= 0
            """)
    int addToBalance(@Param("userId") UUID userId, @Param("delta") int delta);
}
