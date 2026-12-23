/**
 * As contas da venda, iguais às do CalculoVenda da API. Tudo em centavos inteiros: o JavaScript
 * erra com decimais (0,1 + 0,2 = 0,30000000000000004), e dinheiro não pode errar centavo.
 * Usado pela tela do balcão (prévia do total) e pelo modo demonstração (a "API" de mentira).
 */
import type { FormaPagamento, TipoDesconto, TipoVenda } from '../api/tipos';

export const LIMITE_DESCONTO_FUNCIONARIO = 10;

export class ErroCalculo extends Error {}

export const paraCentavos = (reais: number) => Math.round(reais * 100);
export const paraReais = (centavos: number) => centavos / 100;

/** Divisão com arredondamento HALF_UP (meio centavo sobe), só para valores positivos. */
const dividir = (a: number, b: number) => Math.round(a / b + 1e-9);

/** Preço de um item: por unidade, ou preço/kg × gramas ÷ 1000 no granel. */
export function totalDoItemCentavos(preco: number, quantidade: number, tipoVenda: TipoVenda): number {
  const precoCentavos = paraCentavos(preco);
  return tipoVenda === 'GRANEL' ? dividir(precoCentavos * quantidade, 1000) : precoCentavos * quantidade;
}

export function descontoCentavos(subtotal: number, tipo: TipoDesconto | null, valor: number | null): number {
  if (!tipo || valor === null || valor === 0) return 0;
  if (valor < 0) throw new ErroCalculo('o desconto não pode ser negativo');
  if (tipo === 'VALOR') return paraCentavos(valor);
  if (valor > 100) throw new ErroCalculo('desconto em porcentagem vai de 0 a 100');
  return dividir(subtotal * Math.round(valor * 100), 10_000);
}

export interface ResultadoVenda {
  subtotal: number;
  desconto: number;
  total: number;
  valorRecebido: number | null;
  troco: number | null;
  taxa: number;
}

const moeda = (centavos: number) =>
  (centavos / 100).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' }).replace(/\u00a0/g, ' ');

/** Mesma ordem de checagens e mesmas mensagens do CalculoVenda.calcular. Valores em centavos. */
export function calcularVenda(totaisDosItens: number[], tipoDesconto: TipoDesconto | null, valorDesconto: number | null,
  forma: FormaPagamento, valorRecebido: number | null, taxaPercentual: number): ResultadoVenda {
  if (totaisDosItens.length === 0) throw new ErroCalculo('a venda precisa de pelo menos um item');
  const subtotal = totaisDosItens.reduce((s, x) => s + x, 0);
  const desconto = descontoCentavos(subtotal, tipoDesconto, valorDesconto);
  if (desconto >= subtotal) throw new ErroCalculo('o desconto não pode ser igual ou maior que o subtotal');
  const total = subtotal - desconto;
  let recebido: number | null = null;
  let troco: number | null = null;
  if (forma === 'DINHEIRO') {
    if (valorRecebido === null) throw new ErroCalculo('informe o valor recebido em dinheiro');
    recebido = paraCentavos(valorRecebido);
    if (recebido < total) throw new ErroCalculo(`valor recebido menor que o total de ${moeda(total)}`);
    troco = recebido - total;
  } else if (valorRecebido !== null) {
    throw new ErroCalculo('valor recebido é só para pagamento em dinheiro');
  }
  const taxa = dividir(total * Math.round(taxaPercentual * 100), 10_000);
  return { subtotal, desconto, total, valorRecebido: recebido, troco, taxa };
}

/** Desconto acima de 10% do subtotal (comparando em centavos já arredondados)? O funcionário precisa do dono. */
export const passaDoLimite = (subtotal: number, desconto: number) =>
  desconto > dividir(subtotal * LIMITE_DESCONTO_FUNCIONARIO, 100);
