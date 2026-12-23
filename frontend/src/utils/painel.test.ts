import { agruparDias, comparar, linkWhatsapp } from './painel';

const dias = (n: number) => Array.from({ length: n }, (_, i) => ({ dia: `2026-01-${String(i + 1).padStart(2, '0')}`, total: 0.1 }));

describe('painel', () => {
  it('uma barra por dia até 45 dias; depois, uma por semana', () => {
    expect(agruparDias(dias(30))).toHaveLength(30);
    const semanas = agruparDias(dias(46));
    expect(semanas).toHaveLength(7);
    expect(semanas[0]).toEqual({ de: '2026-01-01', ate: '2026-01-07', total: 0.7 });
  });

  it('compara com o período anterior sem dividir por zero', () => {
    expect(comparar(150, 100)).toBe('50% a mais que no período anterior');
    expect(comparar(50, 100)).toBe('50% a menos que no período anterior');
    expect(comparar(50, 0)).toMatch(/sem vendas/);
  });

  it('link do WhatsApp leva o código do país e o texto escapado', () => {
    expect(linkWhatsapp('11900000003', 'Oi & tchau')).toBe('https://wa.me/5511900000003?text=Oi%20%26%20tchau');
  });
});
