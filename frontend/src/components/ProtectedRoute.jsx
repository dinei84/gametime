import { Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

/**
 * Portão das rotas privadas.
 *
 * Espera a revalidação do token terminar antes de decidir — sem isso, um F5 numa
 * rota protegida jogaria o usuário para o login antes de o /auth/me responder.
 */
export function ProtectedRoute() {
  const { isAuthenticated, loading } = useAuth();
  const location = useLocation();

  if (loading) {
    return <p className="feedback">Verificando sessão…</p>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  return <Outlet />;
}
