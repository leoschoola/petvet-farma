import { requisicao } from './config';
import type { Avisos, Credito, EntregaCep, Pedido, PedidoPedido, PedidoResumo, Recompra, FormaPagamento } from './tipos';

const post = (corpo?: unknown): RequestInit => ({ method: 'POST', body: corpo === undefined ? undefined : JSON.stringify(corpo) });

export const consultarCep = (cep: string) => requisicao<EntregaCep>(`/entrega/cep/${cep.replace(/\D/g, '')}`);
export const criarPedido = (pedido: PedidoPedido) => requisicao<Pedido>('/pedidos', post(pedido));
export const meusPedidos = () => requisicao<PedidoResumo[]>('/pedidos/meus');
export const comprarDeNovo = () => requisicao<Recompra[]>('/pedidos/comprar-de-novo');
export const meuCredito = () => requisicao<Credito>('/pedidos/credito');
export const buscarPedido = (id: number) => requisicao<Pedido>(`/pedidos/${id}`);
export const cancelarPedido = (id: number) => requisicao<Pedido>(`/pedidos/${id}/cancelar`, post());
export const pedidosDaEquipe = (ativos = true) => requisicao<PedidoResumo[]>(`/pedidos?ativos=${ativos}`);
export const avancarPedido = (id: number) => requisicao<Pedido>(`/pedidos/${id}/avancar`, post());
export const registrarRetirada = (id: number, formaPagamento: FormaPagamento, parcelas: number, valorRecebido: number | null) =>
  requisicao<Pedido>(`/pedidos/${id}/retirada`, post({ formaPagamento, parcelas, valorRecebido }));
export const meusAvisos = () => requisicao<Avisos>('/notificacoes');
export const marcarAvisosLidos = () => requisicao<void>('/notificacoes/lidas', post());
