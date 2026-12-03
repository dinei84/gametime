import { Link, Navigate, Outlet, useLocation } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

/** Texto da recusa conforme quem pode entrar — a mensagem segue os papéis, não o contrário. */
const DENIAL_BY_ROLE = {
  PARENT: 'Esta área é exclusiva de pais e mães.',
  CHILD: 'Esta área é dos filhos.',
};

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
    const denial = roles.length === 1 ? DENIAL_BY_ROLE[roles[0]] : null;

    return (
      <section className="card">
        <h1>Sem permissão</h1>
        <p className="subtitle">{denial ?? 'Esta área não é para o seu perfil.'}</p>
        <p className="switch">
          <Link to="/dashboard">Voltar ao meu painel</Link>
        </p>
      </section>
    );
  }

  return <Outlet />;
}
