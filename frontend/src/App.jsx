import { Navigate, Route, Routes } from 'react-router-dom';
import { ProtectedRoute } from './components/ProtectedRoute';
import { ChildrenPage } from './pages/ChildrenPage';
import { DashboardPage } from './pages/DashboardPage';
import { LoginPage } from './pages/LoginPage';
import { MyTasksPage } from './pages/MyTasksPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { RegisterPage } from './pages/RegisterPage';
import { TasksPage } from './pages/TasksPage';

export function App() {
  return (
    <div className="app">
      <header className="app-header">
        <span className="logo">GameTime</span>
      </header>

      <main>
        <Routes>
          <Route path="/" element={<Navigate to="/dashboard" replace />} />
          <Route path="/login" element={<LoginPage />} />
          <Route path="/register" element={<RegisterPage />} />

          {/* Tudo aqui dentro exige token válido. */}
          <Route element={<ProtectedRoute />}>
            <Route path="/dashboard" element={<DashboardPage />} />
          </Route>

          {/*
            Área administrativa. A lista de papéis espelha o @PreAuthorize do
            ChildController e do TaskController: só PARENT. Divergir daqui faria o
            responsável ver a tela e tomar 403 ao salvar.
          */}
          <Route element={<ProtectedRoute roles={['PARENT']} />}>
            <Route path="/children" element={<ChildrenPage />} />
            <Route path="/tasks" element={<TasksPage />} />
          </Route>

          {/* Área do filho. Espelha o @PreAuthorize do ChildTaskController: só CHILD. */}
          <Route element={<ProtectedRoute roles={['CHILD']} />}>
            <Route path="/my-tasks" element={<MyTasksPage />} />
          </Route>

          <Route path="*" element={<NotFoundPage />} />
        </Routes>
      </main>
    </div>
  );
}
