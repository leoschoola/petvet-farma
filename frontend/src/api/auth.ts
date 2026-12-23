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

/** Os outros aparelhos saem da conta. Este continua, com o token novo da resposta. */
export function trocarSenha(senhaAtual: string, novaSenha: string): Promise<LoginResposta> {
  return requisicao('/auth/senha', { method: 'PUT', body: JSON.stringify({ senhaAtual, novaSenha }) });
}

export function eu(): Promise<Usuario> {
  return requisicao('/auth/eu');
}
