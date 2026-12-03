package com.gametime.modules.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Dados de cadastro de um filho (US02).
 *
 * <p>Não há campo de família: ela vem do token do pai autenticado. Aceitar
 * {@code familyId} no corpo permitiria a um pai plantar um filho em outra família.</p>
 *
 * @param name      nome do filho
 * @param username  credencial de login — ver ADR-006
 * @param password  senha em texto puro, nunca persistida
 * @param birthDate data de nascimento
 */
public record CreateChildRequest(

        @NotBlank(message = "Nome é obrigatório")
        @Size(max = 100, message = "Nome deve ter no máximo 100 caracteres")
        String name,

        @NotBlank(message = "Usuário é obrigatório")
        @Size(min = 3, max = 50, message = "Usuário deve ter entre 3 e 50 caracteres")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$",
                message = "Usuário aceita apenas letras, números, ponto, hífen e sublinhado")
        String username,

        // Mínimo menor que o do pai (8) de propósito: quem digita esta senha é uma
        // criança. O que ela protege é o próprio saldo de minutos, e o atacante
        // plausível é um irmão, não a internet.
        @NotBlank(message = "Senha é obrigatória")
        @Size(min = 6, max = 72, message = "Senha deve ter entre 6 e 72 caracteres")
        String password,

        @NotNull(message = "Data de nascimento é obrigatória")
        @Past(message = "Data de nascimento deve estar no passado")
        LocalDate birthDate) {
}
