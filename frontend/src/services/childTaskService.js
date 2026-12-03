import { request } from './api';

/** US06 — o que este filho pode fazer agora. */
export function fetchMyTasks(token, { page = 0, size = 20 } = {}) {
  return request(`/my-tasks?page=${page}&size=${size}`, { token });
}

/**
 * US07a — "Pegar tarefa".
 *
 * Pode falhar com 409 por um motivo legítimo: outro filho pegou primeiro. Quem
 * chama precisa recarregar a lista depois do erro, não só mostrá-lo.
 */
export function claimTask(token, taskId) {
  return request(`/my-tasks/${taskId}/claim`, { method: 'POST', token });
}

/** US07 — "Concluir": manda a tarefa para a aprovação do responsável. */
export function completeTask(token, taskId) {
  return request(`/my-tasks/${taskId}/complete`, { method: 'POST', token });
}
