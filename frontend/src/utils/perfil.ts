import type { Usuario } from '../api/tipos';

/** Para onde cada perfil vai depois de entrar. */
export function inicioDoPerfil(usuario: Pick<Usuario, 'perfil'>): string {
  if (usuario.perfil === 'CLIENTE') return '/meus-pets';
  if (usuario.perfil === 'DONO') return '/equipe';
  return '/clientes';
}
