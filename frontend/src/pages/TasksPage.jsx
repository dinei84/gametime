import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { FormField } from '../components/FormField';
import { SelectField } from '../components/SelectField';
import { useAuth } from '../hooks/useAuth';
import * as childService from '../services/childService';
import * as taskService from '../services/taskService';

const CATEGORIES = [
  { value: 'CHORES', label: 'Tarefa doméstica' },
  { value: 'READING', label: 'Leitura' },
  { value: 'PHYSICAL', label: 'Atividade física' },
  { value: 'SCHOOL', label: 'Escola' },
];

const TYPES = [
  { value: 'PUBLIC', label: 'Pública — qualquer filho pode pegar' },
  { value: 'INDIVIDUAL', label: 'Individual — de um filho específico' },
];

const CATEGORY_LABELS = Object.fromEntries(CATEGORIES.map((c) => [c.value, c.label]));

const STATUS_LABELS = {
  AVAILABLE: 'Disponível',
  IN_PROGRESS: 'Em andamento',
  PENDING_APPROVAL: 'Aguardando aprovação',
  APPROVED: 'Aprovada',
  REJECTED: 'Rejeitada',
};

const EMPTY_FORM = {
  title: '',
  description: '',
  category: 'CHORES',
  type: 'PUBLIC',
  rewardMinutes: '30',
  assigneeId: '',
};

function formatReward(minutes) {
  if (minutes < 60) return `${minutes}min`;
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest === 0 ? `${hours}h` : `${hours}h ${String(rest).padStart(2, '0')}min`;
}

/** US05a e US05b — o pai cria tarefas e vê as que já existem na família. */
export function TasksPage() {
  const { token } = useAuth();

  const [page, setPage] = useState({ content: [], page: 0, totalPages: 0, last: true });
  const [children, setChildren] = useState([]);
  const [listError, setListError] = useState(null);
  const [listLoading, setListLoading] = useState(true);

  const [form, setForm] = useState(EMPTY_FORM);
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState(null);
  const [success, setSuccess] = useState(null);
  const [submitting, setSubmitting] = useState(false);
  const [reviewingTaskId, setReviewingTaskId] = useState(null);

  const loadTasks = useCallback(
    async (pageNumber = 0) => {
      setListLoading(true);
      setListError(null);
      try {
        setPage(await taskService.fetchTasks(token, { page: pageNumber }));
      } catch (error) {
        setListError(error.message);
      } finally {
        setListLoading(false);
      }
    },
    [token],
  );

  useEffect(() => {
    loadTasks(0);
  }, [loadTasks]);

  useEffect(() => {
    // A lista de filhos alimenta o seletor da tarefa individual. Se ela falhar, o
    // formulário continua servindo para tarefas públicas em vez de quebrar inteiro.
    childService
      .fetchChildren(token)
      .then(setChildren)
      .catch(() => setChildren([]));
  }, [token]);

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
      const created = await taskService.createTask(token, form);
      setForm({ ...EMPTY_FORM, category: form.category, type: form.type });
      setSuccess(
        created.assignee
          ? `"${created.title}" criada para ${created.assignee.name}.`
          : `"${created.title}" criada e disponível para todos os filhos.`,
      );
      await loadTasks(0);
    } catch (error) {
      setMessage(error.message);
      setFieldErrors(error.fieldErrors ?? {});
    } finally {
      setSubmitting(false);
    }
  }

  async function review(task, action, describe) {
    setReviewingTaskId(task.id);
    setMessage(null);
    setSuccess(null);
    try {
      const result = await action(token, task.id);
      setSuccess(describe(result));
    } catch (error) {
      setMessage(error.message);
    } finally {
      setReviewingTaskId(null);
      // Recarrega também quando falha: um 409 significa que a tarefa já foi
      // revisada, e a lista na tela está contando outra história.
      await loadTasks(page.page);
    }
  }

  const isIndividual = form.type === 'INDIVIDUAL';
  const noChildren = children.length === 0;

  return (
    <>
      <section className="card">
        <h1>Tarefas</h1>
        <p className="subtitle">Crie tarefas e defina quantos minutos de jogo elas valem.</p>

        <form onSubmit={handleSubmit} noValidate>
          <FormField
            label="Título"
            name="title"
            value={form.title}
            onChange={handleChange}
            error={fieldErrors.title}
            autoComplete="off"
          />
          <FormField
            label="Descrição (opcional)"
            name="description"
            value={form.description}
            onChange={handleChange}
            error={fieldErrors.description}
            autoComplete="off"
          />
          <SelectField
            label="Categoria"
            name="category"
            value={form.category}
            onChange={handleChange}
            options={CATEGORIES}
            error={fieldErrors.category}
          />
          <SelectField
            label="Tipo"
            name="type"
            value={form.type}
            onChange={handleChange}
            options={TYPES}
            error={fieldErrors.type}
          />

          {/*
            O seletor de filho só existe quando o tipo é INDIVIDUAL. Mostrá-lo sempre
            convidaria a preencher um campo que o backend recusa numa tarefa pública.
          */}
          {isIndividual && (
            <SelectField
              label="Filho"
              name="assigneeId"
              value={form.assigneeId}
              onChange={handleChange}
              options={[
                { value: '', label: noChildren ? 'Nenhum filho cadastrado' : 'Escolha um filho' },
                ...children.map((child) => ({ value: child.id, label: child.name })),
              ]}
              error={fieldErrors.assigneeId}
              hint={noChildren ? 'Cadastre um filho antes de criar uma tarefa individual.' : undefined}
            />
          )}

          <FormField
            label="Vale quantos minutos"
            name="rewardMinutes"
            type="number"
            min="1"
            max="1440"
            value={form.rewardMinutes}
            onChange={handleChange}
            error={fieldErrors.rewardMinutes}
            hint="Entre 1 e 1440 minutos."
          />

          {message && <p className="error" role="alert">{message}</p>}
          {success && <p className="success" role="status">{success}</p>}

          <button type="submit" disabled={submitting}>
            {submitting ? 'Criando…' : 'Criar tarefa'}
          </button>
        </form>
      </section>

      <section className="card">
        <h2>Tarefas da família</h2>

        {listLoading && <p className="feedback">Carregando…</p>}
        {listError && <p className="error" role="alert">{listError}</p>}

        {!listLoading && !listError && page.content.length === 0 && (
          <p className="feedback">Nenhuma tarefa criada ainda.</p>
        )}

        {page.content.length > 0 && (
          <ul className="task-list">
            {page.content.map((task) => (
              <li key={task.id}>
                <div className="task-head">
                  <strong>{task.title}</strong>
                  <span className="reward">{formatReward(task.rewardMinutes)}</span>
                </div>
                {task.description && <p className="task-description">{task.description}</p>}
                <div className="task-meta">
                  <span className="tag">{CATEGORY_LABELS[task.category] ?? task.category}</span>
                  <span className="tag">
                    {task.type === 'PUBLIC' ? 'Pública' : 'Individual'}
                  </span>
                  <span>
                    {task.assignee
                      ? `${task.assignee.name} — ${STATUS_LABELS[task.assignee.status] ?? task.assignee.status}`
                      : 'Disponível para todos'}
                  </span>
                </div>

                {/*
                  Só aparece no que está aguardando revisão. Aprovar credita o saldo
                  na hora, então o botão não existe em nenhum outro estado.
                */}
                {task.assignee?.status === 'PENDING_APPROVAL' && (
                  <div className="review-actions">
                    <button
                      type="button"
                      disabled={reviewingTaskId === task.id}
                      onClick={() =>
                        review(task, taskService.approveTask, (result) =>
                          `${result.childName} recebeu ${formatReward(result.creditedMinutes)}. ` +
                          `Saldo agora: ${formatReward(result.balanceMinutes)}.`,
                        )
                      }
                    >
                      {reviewingTaskId === task.id ? 'Aprovando…' : 'Aprovar'}
                    </button>
                    <button
                      type="button"
                      className="secondary"
                      disabled={reviewingTaskId === task.id}
                      onClick={() =>
                        review(task, taskService.rejectTask, (result) =>
                          `"${result.title}" foi rejeitada. Nenhum minuto creditado.`,
                        )
                      }
                    >
                      Rejeitar
                    </button>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}

        {page.totalPages > 1 && (
          <div className="pager">
            <button
              type="button"
              className="secondary"
              disabled={page.page === 0 || listLoading}
              onClick={() => loadTasks(page.page - 1)}
            >
              Anterior
            </button>
            <span className="feedback">
              Página {page.page + 1} de {page.totalPages}
            </span>
            <button
              type="button"
              className="secondary"
              disabled={page.last || listLoading}
              onClick={() => loadTasks(page.page + 1)}
            >
              Próxima
            </button>
          </div>
        )}

        <p className="switch">
          <Link to="/dashboard">Voltar ao painel</Link>
        </p>
      </section>
    </>
  );
}
