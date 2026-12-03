package com.gametime.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Origens autorizadas a chamar a API.
 *
 * <p>Lista explícita em vez de curinga: o frontend da OS-005 roda em outra porta e
 * precisa ser liberado nominalmente.</p>
 */
@ConfigurationProperties(prefix = "gametime.cors")
public record CorsProperties(List<String> allowedOrigins) {
}
