import { requisicao } from './config';
import type { ClientePedido, LoginResposta, Usuario } from './tipos';

export function entrar(email: string, senha: string): Promise<LoginResposta> {
  return requisicao('/auth/login', { method: 'POST', body: JSON.stringify({ email, senha }) });
}

export interface CadastroPedido extends ClientePedido {
  email: string;
  senha: string;
  cpf: string;
}

export function cadastrar(pedido: CadastroPedido): Promise<LoginResposta> {
  return requisicao('/auth/cadastro', { method: 'POST', body: JSON.stringify(pedido) });
}

export function eu(): Promise<Usuario> {
  return requisicao('/auth/eu');
}
