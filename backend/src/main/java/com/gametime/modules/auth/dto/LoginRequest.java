package com.gametime.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Credenciais de login (US01, US03).
 *
 * @param identifier e-mail, para {@code PARENT} e {@code GUARDIAN}, ou usuário, para
 *                   {@code CHILD}. Um único campo para os dois papéis — ver ADR-006.
 */
public record LoginRequest(

        @NotBlank(message = "E-mail ou usuário é obrigatório")
        String identifier,

        @NotBlank(message = "Senha é obrigatória")
        String password) {
}
