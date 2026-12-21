import { describe, expect, it } from 'vitest';
import { calcularPedido, diasDeRetirada, sinalCentavos } from './pedido';

describe('contas do pedido online', () => {
  it('entrega soma R$ 5 de frete e cobra tudo agora', () => {
    const r = calcularPedido([4990, 1000], 'ENTREGA', 0, false);
    expect(r).toEqual({ subtotal: 5990, frete: 500, total: 6490, devidoAgora: 6490, creditoUsado: 0, pagarOnline: 6490 });
  });

  it('retirada não tem frete e cobra 20% de sinal, meio centavo sobe', () => {
    expect(sinalCentavos(1003)).toBe(201); // 200,6 → 201
    expect(sinalCentavos(1002)).toBe(200); // 200,4 → 200
    expect(sinalCentavos(1002.5 * 2)).toBe(401); // 400,999… → 401
    const r = calcularPedido([10000], 'RETIRADA', 0, false);
    expect(r.frete).toBe(0);
    expect(r.devidoAgora).toBe(2000);
  });

  it('crédito abate só até o que é devido agora', () => {
    expect(calcularPedido([10000], 'RETIRADA', 5000, true).creditoUsado).toBe(2000);
    expect(calcularPedido([10000], 'RETIRADA', 5000, true).pagarOnline).toBe(0);
    expect(calcularPedido([10000], 'ENTREGA', 1200, true).pagarOnline).toBe(9300);
    expect(calcularPedido([10000], 'ENTREGA', 1200, false).creditoUsado).toBe(0);
  });

  it('dias de retirada vão de hoje a 7 dias, sem domingo', () => {
    const sabado = new Date(2026, 11, 19, 15); // 19/12/2026 é sábado
    const dias = diasDeRetirada(sabado);
    expect(dias[0]).toBe('2026-12-19');
    expect(dias).not.toContain('2026-12-20');
    expect(dias.at(-1)).toBe('2026-12-26');
    expect(dias).toHaveLength(7);
  });
});
