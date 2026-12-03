package com.gametime.modules.user.entity;

/** Perfis de acesso do sistema. Mapeia o tipo PostgreSQL {@code user_role}. */
public enum UserRole {
    /** Administrador da família: cria tarefas, aprova, ajusta saldo e define limites. */
    PARENT,
    /** Filho: visualiza tarefas, registra conclusões e controla o timer. */
    CHILD,
    /** Responsável convidado: aprova tarefas, mas não altera regras da família. */
    GUARDIAN
}
