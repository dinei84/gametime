import { request } from './api';

/**
 * US05a, US05b — página de tarefas da família do pai autenticado.
 *
 * A paginação não é opcional: o backend impõe um teto ao tamanho pedido, então
 * pedir "tudo" devolve a primeira página, não a tabela inteira.
 */
export function fetchTasks(token, { page = 0, size = 20 } = {}) {
  return request(`/tasks?page=${page}&size=${size}`, { token });
}

/**
 * US05a, US05b — cria uma tarefa.
 *
 * `assigneeId` só vai no corpo quando o tipo é INDIVIDUAL. Mandá-lo numa tarefa
 * pública é recusado pelo backend de propósito — seria um formulário dizendo uma
 * coisa e o servidor gravando outra.
 */
export function createTask(token, { title, description, category, type, rewardMinutes, assigneeId }) {
  return request('/tasks', {
    method: 'POST',
    token,
    body: {
      title,
      description: description || null,
      category,
      type,
      rewardMinutes: Number(rewardMinutes),
      assigneeId: type === 'INDIVIDUAL' ? assigneeId : null,
    },
  });
}

/**
 * US08 — aprova a conclusão e credita o saldo do filho.
 *
 * Pode falhar com 409 quando a tarefa já foi revisada — por outro responsável
 * ou por um clique repetido. O backend credita uma vez só de qualquer jeito;
 * aqui basta mostrar o aviso e recarregar.
 */
export function approveTask(token, taskId) {
  return request(`/tasks/${taskId}/approve`, { method: 'POST', token });
}

/** US08 — rejeita a conclusão. Nada é creditado. */
export function rejectTask(token, taskId) {
  return request(`/tasks/${taskId}/reject`, { method: 'POST', token });
}
