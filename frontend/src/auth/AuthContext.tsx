import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { api, tokenStore } from '../api/client';
import type { AuthResponse, User } from '../api/types';

interface AuthState {
  user: User | null;
  ready: boolean;
  login: (username: string, password: string) => Promise<void>;
  register: (data: { username: string; email: string; password: string; displayName?: string; team?: string }) => Promise<void>;
  logout: () => void;
}

const AuthContext = createContext<AuthState | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const qc = useQueryClient();
  const [user, setUser] = useState<User | null>(null);
  const [ready, setReady] = useState(false);

  const logout = useCallback(() => {
    tokenStore.clear();
    setUser(null);
    qc.clear();
  }, [qc]);

  useEffect(() => {
    window.addEventListener('devsage:logout', logout);
    if (tokenStore.get()) {
      api<User>('/auth/me').then(setUser).catch(logout).finally(() => setReady(true));
    } else {
      setReady(true);
    }
    return () => window.removeEventListener('devsage:logout', logout);
  }, [logout]);

  const accept = (res: AuthResponse) => {
    tokenStore.set(res.token);
    setUser(res.user);
  };

  const value: AuthState = {
    user,
    ready,
    login: async (username, password) => accept(await api<AuthResponse>('/auth/login', { method: 'POST', body: { username, password } })),
    register: async (data) => accept(await api<AuthResponse>('/auth/register', { method: 'POST', body: data })),
    logout,
  };
  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
