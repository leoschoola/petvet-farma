/**
 * As contas do pedido online, iguais às do CalculoPedido da API (em centavos inteiros).
 * A tela usa para a prévia; o modo demonstração usa como "API". Quem manda é sempre o servidor.
 */
import type { TipoPedido } from '../api/tipos';

export const FRETE_CENTAVOS = 500;
export const PERCENTUAL_SINAL = 20;
export const DIAS_MAX_RETIRADA = 7;

/** 20% do total, meio centavo sobe (HALF_UP), como o BigDecimal da API. */
export const sinalCentavos = (total: number) => Math.round((total * PERCENTUAL_SINAL) / 100 + 1e-9);

export interface ResultadoPedido {
  subtotal: number;
  frete: number;
  total: number;
  /** Entrega: o total. Retirada: o sinal. */
  devidoAgora: number;
  creditoUsado: number;
  pagarOnline: number;
}

export function calcularPedido(totaisDosItens: number[], tipo: TipoPedido, saldoCredito: number, usarCredito: boolean): ResultadoPedido {
  const subtotal = totaisDosItens.reduce((s, x) => s + x, 0);
  const frete = tipo === 'ENTREGA' ? FRETE_CENTAVOS : 0;
  const total = subtotal + frete;
  const devidoAgora = tipo === 'ENTREGA' ? total : sinalCentavos(total);
  const creditoUsado = usarCredito && saldoCredito > 0 ? Math.min(saldoCredito, devidoAgora) : 0;
  return { subtotal, frete, total, devidoAgora, creditoUsado, pagarOnline: devidoAgora - creditoUsado };
}

/** Data local AAAA-MM-DD (sem passar por UTC, que trocaria o dia à noite). */
export const dataLocal = (d: Date) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;

/** Dias em que dá para retirar: de hoje até 7 dias, menos domingo (a loja não abre). */
export function diasDeRetirada(hoje = new Date()): string[] {
  const dias: string[] = [];
  for (let i = 0; i <= DIAS_MAX_RETIRADA; i++) {
    const d = new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() + i, 12);
    if (d.getDay() !== 0) dias.push(dataLocal(d));
  }
  return dias;
}
