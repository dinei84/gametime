package com.gametime.modules.user.repository;

import com.gametime.modules.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    /** Busca pelo login. Apoiada no índice idx_users_email. */
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);
}
