package com.gametime.modules.task.entity;

/**
 * Tipos de tarefa definidos no RF02. Espelha o tipo {@code task_type} do banco.
 *
 * <p>{@code GROUP} existe no banco desde a V1 e ainda não é aceito pela API — a US05c
 * não está na Sprint 1 e as regras de rateio entre filhos não foram decididas.</p>
 */
public enum TaskType {

    /** Qualquer filho da família pode pegar. O primeiro que pegar a tira dos demais. */
    PUBLIC,

    /** Direcionada a um filho específico; os outros nem a enxergam. */
    INDIVIDUAL,

    /** Todos os filhos participam. Fora de escopo até a US05c. */
    GROUP
}
