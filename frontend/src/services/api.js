const BASE_URL = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080';

/** Erro de API que preserva o status e os erros por campo devolvidos pelo backend. */
export class ApiError extends Error {
  constructor(status, message, fieldErrors) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors ?? null;
  }
}

/**
 * Chamada única à API REST.
 *
 * Traduz o corpo de erro padronizado pelo backend (ApiError do shared/response)
 * em uma exceção, para que as páginas não precisem inspecionar status na mão.
 */
export async function request(path, { method = 'GET', body, token } = {}) {
  const headers = { Accept: 'application/json' };

  if (body !== undefined) {
    headers['Content-Type'] = 'application/json';
  }
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }

  let response;
  try {
    response = await fetch(`${BASE_URL}${path}`, {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
    });
  } catch {
    // Backend fora do ar, DNS, CORS bloqueado: o fetch rejeita sem resposta.
    throw new ApiError(0, 'Não foi possível falar com o servidor. Ele está no ar?');
  }

  if (response.status === 204) {
    return null;
  }

  const payload = await response.json().catch(() => null);

  if (!response.ok) {
    throw new ApiError(
      response.status,
      payload?.message ?? 'Erro inesperado',
      payload?.fieldErrors,
    );
  }

  return payload;
}
