package com.gametime.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Configuração do JWT, lida de {@code application.yml} (RNF06).
 *
 * <p>O segredo vem sempre de variável de ambiente. A aplicação se recusa a subir sem ele
 * ou com um segredo curto demais para HS256, que exige no mínimo 256 bits.</p>
 *
 * @param secret            chave HMAC, mínimo de 32 caracteres
 * @param expirationMinutes validade do access token
 * @param issuer            emissor gravado na claim {@code iss}
 */
@Validated
@ConfigurationProperties(prefix = "gametime.jwt")
public record JwtProperties(

        @NotBlank(message = "O segredo do JWT é obrigatório")
        @Size(min = 32, message = "O segredo do JWT deve ter no mínimo 32 caracteres para HS256")
        String secret,

        @Min(value = 1, message = "A expiração do JWT deve ser de no mínimo 1 minuto")
        long expirationMinutes,

        @NotBlank(message = "O issuer do JWT é obrigatório")
        String issuer) {
}
