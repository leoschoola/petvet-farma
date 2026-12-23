import { requisicao } from './config';
import type {
  Caixa, CaixaResumo, Produto, TaxaCartao, TipoLancamentoCaixa, Venda, VendaPedido, VendaResumo,
} from './tipos';

const json = (method: string, corpo: unknown): RequestInit => ({ method, body: JSON.stringify(corpo) });

/** Caixa aberto agora, ou null (a API responde 204 quando não há). */
export async function caixaAtual(): Promise<Caixa | null> {
  return (await requisicao<Caixa | undefined>('/caixa/atual')) ?? null;
}

export function abrirCaixa(valorAbertura: number): Promise<Caixa> {
  return requisicao('/caixa/abrir', json('POST', { valorAbertura }));
}

export function lancarNoCaixa(tipo: TipoLancamentoCaixa, valor: number, motivo: string): Promise<Caixa> {
  return requisicao('/caixa/lancamentos', json('POST', { tipo, valor, motivo }));
}

export function fecharCaixa(valorContado: number, justificativa: string | null): Promise<Caixa> {
  return requisicao('/caixa/fechar', json('POST', { valorContado, justificativa }));
}

export function historicoCaixas(): Promise<CaixaResumo[]> {
  return requisicao('/caixa');
}

export function buscarCaixa(id: number): Promise<Caixa> {
  return requisicao(`/caixa/${id}`);
}

export function vendasDoCaixa(id: number): Promise<VendaResumo[]> {
  return requisicao(`/caixa/${id}/vendas`);
}

export function registrarVenda(pedido: VendaPedido): Promise<Venda> {
  return requisicao('/vendas', json('POST', pedido));
}

export function buscarVenda(id: number): Promise<Venda> {
  return requisicao(`/vendas/${id}`);
}

/** Leitor de código de barras: um código, um produto (só a equipe). */
export function produtoPorCodigo(codigo: string): Promise<Produto> {
  return requisicao(`/produtos/codigo/${encodeURIComponent(codigo)}`);
}

export function listarTaxas(): Promise<TaxaCartao[]> {
  return requisicao('/taxas-cartao');
}

export function salvarTaxas(taxas: TaxaCartao[]): Promise<TaxaCartao[]> {
  return requisicao('/taxas-cartao', json('PUT', taxas));
}
