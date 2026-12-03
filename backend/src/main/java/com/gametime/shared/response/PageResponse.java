package com.gametime.shared.response;

import org.springframework.data.domain.Page;

import java.util.List;
import java.util.function.Function;

/**
 * Uma página de resultados, no formato que a API devolve.
 *
 * <p>Existe para não serializar o {@code Page} do Spring Data diretamente: a forma interna
 * dele não é um contrato estável e muda entre versões do framework. O que o frontend
 * consome é este formato, que nós controlamos.</p>
 *
 * @param content       os itens desta página
 * @param page          índice da página, começando em zero
 * @param size          tamanho pedido
 * @param totalElements total de itens em todas as páginas
 * @param totalPages    total de páginas
 * @param last          se esta é a última
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean last) {

    public static <E, T> PageResponse<T> of(Page<E> page, Function<E, T> mapper) {
        return new PageResponse<>(
                page.getContent().stream().map(mapper).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast());
    }
}
