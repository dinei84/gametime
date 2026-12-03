import { Link } from 'react-router-dom';

export function NotFoundPage() {
  return (
    <section className="card">
      <h1>Página não encontrada</h1>
      <p className="subtitle">O endereço acessado não existe.</p>
      <Link to="/">Voltar ao início</Link>
    </section>
  );
}
