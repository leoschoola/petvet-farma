import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import type { Perfil } from '../api/tipos';
import { useAuth } from '../context/AuthContext';

interface Props {
  perfis?: Perfil[];
  children: ReactNode;
}

/**
 * Esconde a tela de quem não pode vê-la. É só conforto de navegação: a proteção de verdade
 * está na API, que recusa a requisição (401/403) mesmo que alguém force a URL.
 */
export default function RotaProtegida({ perfis, children }: Props) {
  const { usuario, carregando, saiuPorVontade } = useAuth();
  const local = useLocation();

  if (carregando) return <p className="container pagina">Carregando…</p>;
  // Quem clicou em Sair vai para o início. Quem chegou sem login (ou teve a sessão expirada)
  // vai para o login, que depois devolve à tela pedida.
  if (!usuario && saiuPorVontade) return <Navigate to="/" replace />;
  if (!usuario) return <Navigate to="/entrar" replace state={{ voltarPara: local.pathname }} />;
  if (perfis && !perfis.includes(usuario.perfil)) return <Navigate to="/" replace />;
  return <>{children}</>;
}
