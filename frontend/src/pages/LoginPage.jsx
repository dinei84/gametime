import { useState } from 'react';
import { Link, Navigate, useLocation } from 'react-router-dom';
import { FormField } from '../components/FormField';
import { useAuth } from '../hooks/useAuth';

export function LoginPage() {
  const { signIn, isAuthenticated, loading } = useAuth();
  const location = useLocation();

  const [form, setForm] = useState({ identifier: '', password: '' });
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  if (loading) {
    return <p className="feedback">Verificando sessão…</p>;
  }

  if (isAuthenticated) {
    return <Navigate to={location.state?.from ?? '/dashboard'} replace />;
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
      await signIn(form);
    } catch (error) {
      setMessage(error.message);
      setFieldErrors(error.fieldErrors ?? {});
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <section className="card">
      <h1>Entrar</h1>
      <p className="subtitle">Acesse sua conta do GameTime.</p>

      <form onSubmit={handleSubmit} noValidate>
        {/*
          Um único campo para pai e filho: o pai digita e-mail, o filho digita seu
          usuário. O tipo é "text", não "email", senão a validação do navegador
          recusaria o usuário do filho antes de a requisição sair.
        */}
        <FormField
          label="E-mail ou usuário"
          name="identifier"
          type="text"
          value={form.identifier}
          onChange={handleChange}
          error={fieldErrors.identifier}
          hint="Pai e responsável entram com o e-mail. Filho entra com o usuário."
          autoComplete="username"
        />
        <FormField
          label="Senha"
          name="password"
          type="password"
          value={form.password}
          onChange={handleChange}
          error={fieldErrors.password}
          autoComplete="current-password"
        />

        {message && <p className="error" role="alert">{message}</p>}

        <button type="submit" disabled={submitting}>
          {submitting ? 'Entrando…' : 'Entrar'}
        </button>
      </form>

      <p className="switch">
        Ainda não tem conta? <Link to="/register">Criar conta familiar</Link>
      </p>
    </section>
  );
}
