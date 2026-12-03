import { createContext, useCallback, useEffect, useMemo, useState } from 'react';
import * as authService from '../services/authService';

const TOKEN_STORAGE_KEY = 'gametime.accessToken';

export const AuthContext = createContext(null);

function readStoredToken() {
  try {
    return localStorage.getItem(TOKEN_STORAGE_KEY);
  } catch {
    // Navegador em modo privado ou com storage bloqueado.
    return null;
  }
}

function writeStoredToken(token) {
  try {
    if (token) {
      localStorage.setItem(TOKEN_STORAGE_KEY, token);
    } else {
      localStorage.removeItem(TOKEN_STORAGE_KEY);
    }
  } catch {
    // Sem persistência: a sessão vale só enquanto a aba estiver aberta.
  }
}

/**
 * Estado global de autenticação.
 *
 * O token fica no localStorage para que um F5 não derrube a sessão, e a identidade
 * é sempre reconfirmada no backend via GET /auth/me — o frontend nunca decide
 * sozinho quem o usuário é a partir do conteúdo do token.
 */
export function AuthProvider({ children }) {
  const [token, setToken] = useState(readStoredToken);
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(Boolean(readStoredToken()));

  // Revalida o token guardado ao abrir o app. Se expirou ou foi revogado, desloga.
  useEffect(() => {
    if (!token) {
      setUser(null);
      setLoading(false);
      return;
    }

    let active = true;
    setLoading(true);

    authService
      .fetchCurrentUser(token)
      .then((currentUser) => {
        if (active) setUser(currentUser);
      })
      .catch(() => {
        if (!active) return;
        writeStoredToken(null);
        setToken(null);
        setUser(null);
      })
      .finally(() => {
        if (active) setLoading(false);
      });

    return () => {
      active = false;
    };
  }, [token]);

  const applySession = useCallback((response) => {
    writeStoredToken(response.accessToken);
    setToken(response.accessToken);
  }, []);

  const signIn = useCallback(
    async (credentials) => applySession(await authService.login(credentials)),
    [applySession],
  );

  const signUp = useCallback(
    async (data) => applySession(await authService.register(data)),
    [applySession],
  );

  const signOut = useCallback(() => {
    writeStoredToken(null);
    setToken(null);
    setUser(null);
  }, []);

  const value = useMemo(
    () => ({
      token,
      user,
      loading,
      isAuthenticated: Boolean(token && user),
      signIn,
      signUp,
      signOut,
    }),
    [token, user, loading, signIn, signUp, signOut],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
