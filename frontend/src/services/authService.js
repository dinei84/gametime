import { request } from './api';

/** US01 — cria a conta familiar e já devolve o token. */
export function register({ familyName, name, email, password }) {
  return request('/auth/register', {
    method: 'POST',
    body: { familyName, name, email, password },
  });
}

/**
 * US01, US03 — autentica e devolve o token.
 *
 * `identifier` é o e-mail, para pai e responsável, ou o usuário, para o filho.
 * Um único endpoint atende os dois papéis — ver ADR-006.
 */
export function login({ identifier, password }) {
  return request('/auth/login', {
    method: 'POST',
    body: { identifier, password },
  });
}

/** Identidade por trás do token. Usada para restaurar a sessão ao recarregar a página. */
export function fetchCurrentUser(token) {
  return request('/auth/me', { token });
}
