package com.gametime.modules.auth.dto;

import com.gametime.modules.user.entity.UserRole;

import java.util.UUID;

/** Identidade do usuário por trás do token, devolvida por {@code GET /auth/me}. */
public record AuthenticatedUserResponse(
        UUID userId,
        String name,
        String email,
        String username,
        UserRole role,
        UUID familyId,
        int balanceMinutes) {
}
