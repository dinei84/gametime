package com.gametime.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Dados de criação da conta familiar (US01).
 *
 * @param familyName nome da família, ex: "Família Silva"
 * @param name       nome do pai/mãe que está criando a conta
 * @param email      login do sistema
 * @param password   senha em texto puro — nunca persistida, apenas convertida em hash
 */
public record RegisterRequest(

        @NotBlank(message = "Nome da família é obrigatório")
        @Size(max = 100, message = "Nome da família deve ter no máximo 100 caracteres")
        String familyName,

        @NotBlank(message = "Nome é obrigatório")
        @Size(max = 100, message = "Nome deve ter no máximo 100 caracteres")
        String name,

        @NotBlank(message = "E-mail é obrigatório")
        @Email(message = "E-mail inválido")
        @Size(max = 150, message = "E-mail deve ter no máximo 150 caracteres")
        String email,

        @NotBlank(message = "Senha é obrigatória")
        @Size(min = 8, max = 72, message = "Senha deve ter entre 8 e 72 caracteres")
        String password) {
}
