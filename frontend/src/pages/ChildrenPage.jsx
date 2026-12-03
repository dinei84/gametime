import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { FormField } from '../components/FormField';
import { useAuth } from '../hooks/useAuth';
import * as childService from '../services/childService';

const EMPTY_FORM = { name: '', username: '', password: '', birthDate: '' };

function formatBirthDate(isoDate) {
  if (!isoDate) return '—';
  const [year, month, day] = isoDate.split('-');
  return `${day}/${month}/${year}`;
}

function formatBalance(minutes) {
  const hours = Math.floor(minutes / 60);
  return `${hours}h ${String(minutes % 60).padStart(2, '0')}min`;
}

/** US02 — "Gerenciar filhos": cadastro e lista dos filhos da família. */
export function ChildrenPage() {
  const { token } = useAuth();

  const [children, setChildren] = useState([]);
  const [listError, setListError] = useState(null);
  const [listLoading, setListLoading] = useState(true);

  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState(null);
  const [success, setSuccess] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  const loadChildren = useCallback(async () => {
    setListLoading(true);
    setListError(null);
    try {
      setChildren(await childService.fetchChildren(token));
    } catch (error) {
      setListError(error.message);
    } finally {
      setListLoading(false);
    }
  }, [token]);

  useEffect(() => {
    loadChildren();
  }, [loadChildren]);

  function handleChange(name, value) {
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setSubmitting(true);
    setMessage(null);
    setSuccess(null);
    setFieldErrors({});

    try {
      const created = await childService.createChild(token, form);
      setForm(EMPTY_FORM);
      setSuccess(`${created.name} cadastrado. Ele entra com o usuário "${created.username}".`);
      // Recarrega do servidor em vez de inserir na lista local: a lista exibida é
      // sempre a que o backend devolve, nunca uma suposição do navegador.
      await loadChildren();
    } catch (error) {
      setMessage(error.message);
      setFieldErrors(error.fieldErrors ?? {});
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <>
      <section className="card">
        <h1>Gerenciar filhos</h1>
        <p className="subtitle">Cadastre um filho e entregue a ele o usuário e a senha.</p>

        <form onSubmit={handleSubmit} noValidate>
          <FormField
            label="Nome"
            name="name"
            value={form.name}
            onChange={handleChange}
            error={fieldErrors.name}
            autoComplete="off"
          />
          <FormField
            label="Usuário"
            name="username"
            value={form.username}
            onChange={handleChange}
            error={fieldErrors.username}
            hint="É com isso que o filho entra. Letras, números, ponto, hífen e sublinhado."
            autoComplete="off"
          />
          <FormField
            label="Senha do filho"
            name="password"
            type="password"
            value={form.password}
            onChange={handleChange}
            error={fieldErrors.password}
            hint="Mínimo de 6 caracteres."
            autoComplete="new-password"
          />
          <FormField
            label="Data de nascimento"
            name="birthDate"
            type="date"
            value={form.birthDate}
            onChange={handleChange}
            error={fieldErrors.birthDate}
          />

          {message && <p className="error" role="alert">{message}</p>}
          {success && <p className="success" role="status">{success}</p>}

          <button type="submit" disabled={submitting}>
            {submitting ? 'Cadastrando…' : 'Cadastrar filho'}
          </button>
        </form>
      </section>

      <section className="card">
        <h2>Filhos da família</h2>

        {listLoading && <p className="feedback">Carregando…</p>}
        {listError && <p className="error" role="alert">{listError}</p>}

        {!listLoading && !listError && children.length === 0 && (
          <p className="feedback">Nenhum filho cadastrado ainda.</p>
        )}

        {children.length > 0 && (
          <ul className="child-list">
            {children.map((child) => (
              <li key={child.id}>
                <div>
                  <strong>{child.name}</strong>
                  <span className="mono">{child.username}</span>
                </div>
                <div className="child-meta">
                  <span>Nascimento: {formatBirthDate(child.birthDate)}</span>
                  <span>Saldo: {formatBalance(child.balanceMinutes)}</span>
                </div>
              </li>
            ))}
          </ul>
        )}

        <p className="switch">
          <Link to="/dashboard">Voltar ao painel</Link>
        </p>
      </section>
    </>
  );
}
