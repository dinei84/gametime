import { Link } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';

const ROLE_LABELS = {
  PARENT: 'Pai / Mãe',
  GUARDIAN: 'Responsável',
  CHILD: 'Filho',
};

function formatBalance(minutes) {
  const hours = Math.floor(minutes / 60);
  const remaining = minutes % 60;
  return `${hours}h ${String(remaining).padStart(2, '0')}min`;
}

/**
 * Painel do usuário autenticado.
 *
 * Ramifica por papel: o filho vê apenas o próprio saldo, sem nenhum caminho para a
 * área administrativa (US03). Esconder o link é cortesia — a recusa de verdade está
 * no backend, e é o que o teste de integração verifica.
 */
export function DashboardPage() {
  const { user, signOut } = useAuth();
  const isChild = user.role === 'CHILD';

  return (
    <section className="card">
      <h1>Olá, {user.name}</h1>
      <p className="subtitle">{ROLE_LABELS[user.role] ?? user.role}</p>

      <dl className="summary">
        <div>
          <dt>Saldo de jogo</dt>
          <dd className="balance">{formatBalance(user.balanceMinutes)}</dd>
        </div>
        <div>
          <dt>{isChild ? 'Usuário' : 'E-mail'}</dt>
          <dd className={isChild ? 'mono' : undefined}>
            {isChild ? user.username : user.email}
          </dd>
        </div>
        <div>
          <dt>Família</dt>
          <dd className="mono">{user.familyId}</dd>
        </div>
      </dl>

      {isChild ? (
        <>
          <p className="note">
            Seu saldo cresce quando um responsável aprova as tarefas que você concluir.
          </p>
          <nav className="actions">
            <Link className="action" to="/my-tasks">
              Minhas tarefas
            </Link>
          </nav>
        </>
      ) : (
        <nav className="actions">
          <Link className="action" to="/children">
            Gerenciar filhos
          </Link>
          <Link className="action" to="/tasks">
            Tarefas
          </Link>
        </nav>
      )}

      <button type="button" className="secondary" onClick={signOut}>
        Sair
      </button>
    </section>
  );
}
