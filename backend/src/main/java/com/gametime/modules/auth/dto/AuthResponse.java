package com.gametime.modules.auth.dto;

import com.gametime.modules.user.entity.UserRole;

import java.util.UUID;

/**
 * Resposta de autenticação. Nunca carrega o hash da senha.
 *
 * @param accessToken token JWT a ser enviado em {@code Authorization: Bearer <token>}
 * @param expiresIn   validade do token em segundos
 * @param email       preenchido para {@code PARENT} e {@code GUARDIAN}, nulo para {@code CHILD}
 * @param username    preenchido para {@code CHILD}, nulo para os demais — ver ADR-006
 */
public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresIn,
        UUID userId,
        String name,
        String email,
        String username,
        UserRole role,
        UUID familyId) {
}
