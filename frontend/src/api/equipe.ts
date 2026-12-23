import { requisicao } from './config';
import type { Perfil, Usuario } from './tipos';

export function listarEquipe(): Promise<Usuario[]> {
  return requisicao('/equipe');
}

export interface MembroPedido {
  nome: string;
  email: string;
  senha: string;
  perfil: Exclude<Perfil, 'CLIENTE'>;
  crmv?: string;
}

export function cadastrarMembro(pedido: MembroPedido): Promise<Usuario> {
  return requisicao('/equipe', { method: 'POST', body: JSON.stringify(pedido) });
}

export function alterarAtivo(id: number, ativo: boolean): Promise<Usuario> {
  return requisicao(`/equipe/${id}/ativo`, { method: 'PATCH', body: JSON.stringify({ ativo }) });
}
