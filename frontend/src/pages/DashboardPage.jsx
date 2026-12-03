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
 * Painel mínimo do Walking Skeleton.
 *
 * Os dados exibidos vêm de GET /auth/me, ou seja: a existência desta tela prova que
 * o token emitido pelo backend atravessa o frontend e volta autenticado.
 */
export function DashboardPage() {
  const { user, signOut } = useAuth();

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
          <dt>E-mail</dt>
          <dd>{user.email}</dd>
        </div>
        <div>
          <dt>Família</dt>
          <dd className="mono">{user.familyId}</dd>
        </div>
      </dl>

      <p className="note">
        Walking Skeleton concluído: estes dados vieram de <code>GET /auth/me</code>,
        autenticado com o token emitido no login.
      </p>

      <button type="button" className="secondary" onClick={signOut}>
        Sair
      </button>
    </section>
  );
}
