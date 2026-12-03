import { request } from './api';

/** US02 — lista os filhos da família do pai autenticado. */
export function fetchChildren(token) {
  return request('/children', { token });
}

/**
 * US02 — cadastra um filho.
 *
 * Não existe campo de família: o backend a tira do token. Mandá-la daqui não
 * mudaria nada e é exatamente o que o teste de integração comprova.
 */
export function createChild(token, { name, username, password, birthDate }) {
  return request('/children', {
    method: 'POST',
    token,
    body: { name, username, password, birthDate },
  });
}
