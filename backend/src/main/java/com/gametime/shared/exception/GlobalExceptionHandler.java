package com.gametime.shared.exception;

import com.gametime.shared.response.ApiError;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converte exceções em respostas JSON previsíveis.
 *
 * <p>Nenhum handler expõe stack trace: o detalhe técnico vai para o log do servidor,
 * e o cliente recebe apenas a mensagem.</p>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ApiError> handleBusiness(BusinessException exception) {
        HttpStatus status = exception.getStatus();
        return ResponseEntity.status(status)
                .body(ApiError.of(status.value(), status.getReasonPhrase(), exception.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors()
                .forEach(error -> fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        return ResponseEntity.badRequest()
                .body(ApiError.ofValidation(
                        HttpStatus.BAD_REQUEST.value(), "Dados inválidos", fieldErrors));
    }

    /**
     * Credenciais inválidas sempre respondem a mesma mensagem genérica, sem revelar
     * se o que estava errado era a identificação ou a senha — isso impediria enumeração
     * de contas. A mensagem serve a pai (e-mail) e filho (usuário) igualmente.
     */
    @ExceptionHandler({BadCredentialsException.class, AuthenticationException.class})
    public ResponseEntity<ApiError> handleAuthentication(AuthenticationException exception) {
        log.debug("Falha de autenticação: {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(ApiError.of(HttpStatus.UNAUTHORIZED.value(), "Unauthorized",
                        "Usuário ou senha inválidos"));
    }

    /**
     * Autenticado, mas sem permissão para a operação — 403, não 401 nem 500.
     *
     * <p>Este handler é obrigatório: o {@code @PreAuthorize} lança
     * {@code AccessDeniedException} de dentro do controller, portanto ela chega a este
     * advice antes de o Spring Security vê-la. Sem este método, o {@code handleUnexpected}
     * abaixo a converteria em <b>500</b>, escondendo um problema de permissão atrás de um
     * erro de servidor.</p>
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException exception) {
        log.debug("Acesso negado: {}", exception.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(ApiError.of(HttpStatus.FORBIDDEN.value(), "Forbidden",
                        "Você não tem permissão para esta operação"));
    }

    /**
     * Rede de segurança para as constraints do banco.
     *
     * <p>A Service já checa duplicidade antes de gravar, mas duas requisições simultâneas
     * passam as duas checagens e só o índice único do PostgreSQL decide quem ganha. O
     * perdedor recebe 409, não 500. A mensagem é genérica de propósito: o detalhe da
     * constraint é informação de esquema e fica no log.</p>
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ApiError> handleDataIntegrity(DataIntegrityViolationException exception) {
        log.warn("Violação de integridade", exception);
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of(HttpStatus.CONFLICT.value(), "Conflict",
                        "Os dados informados conflitam com um registro existente"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleUnexpected(Exception exception) {
        log.error("Erro não tratado", exception);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiError.of(HttpStatus.INTERNAL_SERVER_ERROR.value(), "Internal Server Error",
                        "Erro interno. Consulte os logs do servidor."));
    }
}
