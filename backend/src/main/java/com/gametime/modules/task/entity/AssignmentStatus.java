package com.gametime.modules.task.entity;

/**
 * Estado do vínculo entre uma tarefa e um filho. Espelha {@code assignment_status}.
 *
 * <p>Fluxo: {@code AVAILABLE → IN_PROGRESS → PENDING_APPROVAL → APPROVED | REJECTED}.</p>
 *
 * <p>Uma tarefa {@code PUBLIC} nunca passa por {@code AVAILABLE}: o vínculo dela só nasce
 * quando um filho a reivindica, e nasce em {@code IN_PROGRESS} — ver ADR-007.</p>
 */
public enum AssignmentStatus {
    AVAILABLE,
    IN_PROGRESS,
    PENDING_APPROVAL,
    APPROVED,
    REJECTED
}
