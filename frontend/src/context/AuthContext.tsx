import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import * as authApi from '../api/auth';
import { guardarToken, lerToken, registrarSessaoExpirada } from '../api/config';
import type { Usuario } from '../api/tipos';

interface AuthValor {
  usuario: Usuario | null;
  /** true enquanto confere, ao abrir o site, se o token salvo ainda vale. */
  carregando: boolean;
  entrar: (email: string, senha: string) => Promise<Usuario>;
  cadastrar: (pedido: authApi.CadastroPedido) => Promise<Usuario>;
  trocarSenha: (senhaAtual: string, novaSenha: string) => Promise<void>;
  /** Sair pelo botão. A sessão que expira não usa isto: ela volta ao login lembrando a tela. */
  sair: () => void;
  /** true depois de sair pelo botão: a RotaProtegida manda ao início, não ao login. */
  saiuPorVontade: boolean;
}

const AuthContexto = createContext<AuthValor | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [usuario, setUsuario] = useState<Usuario | null>(null);
  const [carregando, setCarregando] = useState(() => lerToken() !== null);
  const [saiuPorVontade, setSaiuPorVontade] = useState(false);

  const encerrarSessao = useCallback(() => {
    guardarToken(null);
    setUsuario(null);
  }, []);

  const sair = useCallback(() => {
    setSaiuPorVontade(true);
    encerrarSessao();
  }, [encerrarSessao]);

  // Ao abrir o site com um token salvo, pergunta à API quem é. Se o token expirou, ela
  // responde 401 e a pessoa volta a ser anônima.
  useEffect(() => {
    registrarSessaoExpirada(encerrarSessao);
    if (lerToken()) {
      authApi
        .eu()
        .then(setUsuario)
        .catch(encerrarSessao)
        .finally(() => setCarregando(false));
    }
    return () => registrarSessaoExpirada(null);
  }, [encerrarSessao]);

  const entrar = useCallback(async (email: string, senha: string) => {
    const resposta = await authApi.entrar(email, senha);
    guardarToken(resposta.token);
    setUsuario(resposta.usuario);
    setSaiuPorVontade(false);
    return resposta.usuario;
  }, []);

  const cadastrar = useCallback(async (pedido: authApi.CadastroPedido) => {
    const resposta = await authApi.cadastrar(pedido);
    guardarToken(resposta.token);
    setUsuario(resposta.usuario);
    setSaiuPorVontade(false);
    return resposta.usuario;
  }, []);

  const trocarSenha = useCallback(async (senhaAtual: string, novaSenha: string) => {
    guardarToken((await authApi.trocarSenha(senhaAtual, novaSenha)).token);
  }, []);

  const valor = useMemo(
    () => ({ usuario, carregando, entrar, cadastrar, trocarSenha, sair, saiuPorVontade }),
    [usuario, carregando, entrar, cadastrar, trocarSenha, sair, saiuPorVontade],
  );
  return <AuthContexto.Provider value={valor}>{children}</AuthContexto.Provider>;
}

export function useAuth(): AuthValor {
  const valor = useContext(AuthContexto);
  if (!valor) throw new Error('useAuth precisa estar dentro de <AuthProvider>');
  return valor;
}
