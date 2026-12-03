package com.gametime.modules.game.entity;

/** Origem de uma movimentação de saldo. Espelha o tipo {@code transaction_type} do banco. */
public enum TransactionType {

    /** Aprovação de uma tarefa concluída (US08). */
    TASK_REWARD,

    /** Horas dadas manualmente pelo responsável (US11). */
    BONUS,

    /** Horas retiradas manualmente pelo responsável (US12). */
    PENALTY,

    /** Consumo durante uma sessão de jogo (Sprint 2). */
    GAME_SESSION
}
