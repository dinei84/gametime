import { useContext } from 'react';
import { AuthContext } from '../store/AuthContext';

/** Acesso ao estado de autenticação. Falha alto se usado fora do AuthProvider. */
export function useAuth() {
  const context = useContext(AuthContext);

  if (context === null) {
    throw new Error('useAuth precisa estar dentro de um AuthProvider');
  }

  return context;
}
