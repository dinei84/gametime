import { useState } from 'react';
import { Link, Navigate } from 'react-router-dom';
import { FormField } from '../components/FormField';
import { useAuth } from '../hooks/useAuth';

const EMPTY_FORM = { familyName: '', name: '', email: '', password: '' };

/** US01 — criar conta familiar. */
export function RegisterPage() {
  const { signUp, isAuthenticated, loading } = useAuth();

  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (loading) {
    return <p className="feedback">Verificando sessão…</p>;
  }

  if (isAuthenticated) {
    return <Navigate to="/dashboard" replace />;
  }

  function handleChange(name, value) {
    setForm((current) => ({ ...current, [name]: value }));
  }

  async function handleSubmit(event) {
    event.preventDefault();
    setSubmitting(true);
    setMessage(null);
    setFieldErrors({});

    try {
      await signUp(form);
    } catch (error) {
      setMessage(error.message);
      setFieldErrors(error.fieldErrors ?? {});
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="card">
      <h1>Criar conta familiar</h1>
      <p className="subtitle">Você será o administrador da família.</p>

      <form onSubmit={handleSubmit} noValidate>
        <FormField
          label="Nome da família"
          name="familyName"
          value={form.familyName}
          onChange={handleChange}
          error={fieldErrors.familyName}
          placeholder="Família Silva"
        />
        <FormField
          label="Seu nome"
          name="name"
          value={form.name}
          onChange={handleChange}
          error={fieldErrors.name}
          autoComplete="name"
        />
        <FormField
          label="E-mail"
          name="email"
          type="email"
          value={form.email}
          onChange={handleChange}
          error={fieldErrors.email}
          autoComplete="email"
        />
        <FormField
          label="Senha"
          name="password"
          type="password"
          value={form.password}
          onChange={handleChange}
          error={fieldErrors.password}
          autoComplete="new-password"
          hint="Mínimo de 8 caracteres"
        />

        {message && <p className="error" role="alert">{message}</p>}

        <button type="submit" disabled={submitting}>
          {submitting ? 'Criando conta…' : 'Criar conta'}
        </button>
      </form>

      <p className="switch">
        Já tem conta? <Link to="/login">Entrar</Link>
      </p>
    </section>
  );
}
