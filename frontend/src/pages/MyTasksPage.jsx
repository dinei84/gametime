import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useAuth } from '../hooks/useAuth';
import * as childTaskService from '../services/childTaskService';

const CATEGORY_LABELS = {
  CHORES: 'Tarefa doméstica',
  READING: 'Leitura',
  PHYSICAL: 'Atividade física',
  SCHOOL: 'Escola',
};

function formatReward(minutes) {
  if (minutes < 60) return `${minutes}min`;
  const hours = Math.floor(minutes / 60);
  const rest = minutes % 60;
  return rest === 0 ? `${hours}h` : `${hours}h ${String(rest).padStart(2, '0')}min`;
}

/** US06, US07 e US07a — a lista do filho: o que dá para pegar e o que dá para concluir. */
export function MyTasksPage() {
  const { token } = useAuth();

  const [page, setPage] = useState({ content: [], page: 0, totalPages: 0, last: true });
  const [loading, setLoading] = useState(true);
  const [listError, setListError] = useState(null);
  const [message, setMessage] = useState(null);
  const [success, setSuccess] = useState(null);
  const [busyTaskId, setBusyTaskId] = useState(null);

  const loadTasks = useCallback(
    async (pageNumber = 0) => {
      setLoading(true);
      setListError(null);
      try {
        setPage(await childTaskService.fetchMyTasks(token, { page: pageNumber }));
      } catch (error) {
        setListError(error.message);
      } finally {
        setLoading(false);
      }
    },
    [token],
  );

  useEffect(() => {
    loadTasks(0);
  }, [loadTasks]);

  async function act(task, action, onSuccess) {
    setBusyTaskId(task.id);
    setMessage(null);
    setSuccess(null);
    try {
      await action(token, task.id);
      setSuccess(onSuccess);
    } catch (error) {
      setMessage(error.message);
    } finally {
      setBusyTaskId(null);
      // Recarrega mesmo quando dá erro: um 409 significa que a lista mudou debaixo
      // do filho, e mostrar a lista velha junto com o aviso seria contraditório.
      await loadTasks(page.page);
    }
  }

  return (
    <section className="card">
      <h1>Minhas tarefas</h1>
      <p className="subtitle">Pegue uma tarefa, faça e marque como concluída.</p>

      {message && <p className="error" role="alert">{message}</p>}
      {success && <p className="success" role="status">{success}</p>}

      {loading && <p className="feedback">Carregando…</p>}
      {listError && <p className="error" role="alert">{listError}</p>}

      {!loading && !listError && page.content.length === 0 && (
        <p className="feedback">Nenhuma tarefa para você agora.</p>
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
                {task.status === 'IN_PROGRESS' && <span className="tag">Você pegou</span>}
              </div>

              {/*
                Uma tarefa pública ainda sem dono precisa ser pega antes de concluída —
                é o que o backend exige, e repetir a regra aqui evita um 409 previsível.
              */}
              {task.status === null ? (
                <button
                  type="button"
                  disabled={busyTaskId === task.id}
                  onClick={() =>
                    act(task, childTaskService.claimTask, `"${task.title}" é sua. Boa sorte!`)
                  }
                >
                  {busyTaskId === task.id ? 'Pegando…' : 'Pegar tarefa'}
                </button>
              ) : (
                <button
                  type="button"
                  disabled={busyTaskId === task.id}
                  onClick={() =>
                    act(
                      task,
                      childTaskService.completeTask,
                      `"${task.title}" foi enviada para aprovação.`,
                    )
                  }
                >
                  {busyTaskId === task.id ? 'Enviando…' : 'Concluir'}
                </button>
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
            disabled={page.page === 0 || loading}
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
            disabled={page.last || loading}
            onClick={() => loadTasks(page.page + 1)}
          >
            Próxima
          </button>
        </div>
      )}

      <p className="switch">
        <Link to="/dashboard">Voltar ao meu painel</Link>
      </p>
    </section>
  );
}
