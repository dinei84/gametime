import { Link, Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

/**
 * Portão das rotas privadas.
 *
 * Espera a revalidação do token terminar antes de decidir — sem isso, um F5 numa
 * rota protegida jogaria o usuário para o login antes de o /auth/me responder.
 *
 * `roles` restringe a rota a papéis específicos. É conveniência de interface, não
 * segurança: a autorização que vale é a do backend, com @PreAuthorize. Esconder a
 * tela sem proteger o endpoint não protegeria nada.
 */
export function ProtectedRoute({ roles }) {
  const { isAuthenticated, loading, user } = useAuth();
  const location = useLocation();

  if (loading) {
    return <p className="feedback">Verificando sessão…</p>;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }

  if (roles && !roles.includes(user.role)) {
    return (
      <section className="card">
        <h1>Sem permissão</h1>
        <p className="subtitle">Esta área é exclusiva de pais e mães.</p>
        <p className="switch">
          <Link to="/dashboard">Voltar ao meu painel</Link>
        </p>
      </section>
    );
  }

  return <Outlet />;
}
