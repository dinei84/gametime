package com.gametime.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Credenciais de login (US01, US03). */
public record LoginRequest(

        @NotBlank(message = "E-mail é obrigatório")
        String email,

        @NotBlank(message = "Senha é obrigatória")
        String password) {
}
