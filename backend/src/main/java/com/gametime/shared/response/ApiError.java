package com.gametime.shared.response;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Corpo padrão de erro da API.
 *
 * <p>Nunca carrega stack trace nem detalhe interno: o cliente recebe apenas o que
 * precisa para corrigir a requisição.</p>
 *
 * @param status      código HTTP
 * @param error       nome curto do erro
 * @param message     mensagem legível
 * @param fieldErrors erros por campo, quando a falha é de validação
 * @param timestamp   momento da falha
 */
public record ApiError(
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors,
        OffsetDateTime timestamp) {

    public static ApiError of(int status, String error, String message) {
        return new ApiError(status, error, message, null, OffsetDateTime.now());
    }

    public static ApiError ofValidation(int status, String message, Map<String, String> fieldErrors) {
        return new ApiError(status, "Validation Failed", message, fieldErrors, OffsetDateTime.now());
    }
}
