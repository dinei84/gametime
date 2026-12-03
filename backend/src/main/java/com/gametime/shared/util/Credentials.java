package com.gametime.shared.util;

/**
 * Normalização das credenciais de login.
 *
 * <p>E-mail e usuário seguem a <b>mesma</b> regra — minúsculas, sem espaços nas pontas —
 * então existe um único método. Dois métodos idênticos acabariam divergindo com o tempo.</p>
 *
 * <p>Existe em um único lugar de propósito: se o cadastro normalizasse de um jeito e o
 * login de outro, o usuário conseguiria se cadastrar e não conseguiria entrar.</p>
 */
public final class Credentials {

    private Credentials() {
    }

    /**
     * Minúsculas e sem espaços nas pontas.
     *
     * <p>Para o e-mail, evita contas duplicadas. Para o usuário, é o que garante a
     * constraint {@code chk_username_format} do banco: normalizar aqui transforma em
     * sucesso o que chegaria como erro 500 vindo do PostgreSQL. Ver ADR-006.</p>
     */
    public static String normalize(String raw) {
        return raw == null ? null : raw.trim().toLowerCase();
    }
}
