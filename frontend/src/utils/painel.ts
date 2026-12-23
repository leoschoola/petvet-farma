import type { DiaDeVenda } from '../api/tipos';

export interface Barra {
  /** Primeiro dia da barra (AAAA-MM-DD). */
  de: string;
  /** Último dia da barra; igual a "de" quando a barra é um dia só. */
  ate: string;
  total: number;
}

/** Até 45 dias, uma barra por dia. Acima disso as barras ficariam finas demais: uma por semana. */
export function agruparDias(dias: DiaDeVenda[]): Barra[] {
  const tamanho = dias.length > 45 ? 7 : 1;
  const barras: Barra[] = [];
  for (let i = 0; i < dias.length; i += tamanho) {
    const grupo = dias.slice(i, i + tamanho);
    barras.push({ de: grupo[0].dia, ate: grupo[grupo.length - 1].dia, total: Math.round(grupo.reduce((s, d) => s + d.total * 100, 0)) / 100 });
  }
  return barras;
}

/** "+12% que no período anterior". Sem base de comparação, não inventa porcentagem. */
export function comparar(atual: number, anterior: number): string {
  if (anterior === 0) return 'sem vendas no período anterior para comparar';
  const variacao = Math.round(((atual - anterior) / anterior) * 100);
  if (variacao === 0) return 'igual ao período anterior';
  return `${Math.abs(variacao)}% ${variacao > 0 ? 'a mais' : 'a menos'} que no período anterior`;
}

/** Link que abre a conversa com o texto pronto. O telefone do cadastro não tem o 55. */
export function linkWhatsapp(telefone: string, texto: string): string {
  return `https://wa.me/55${telefone}?text=${encodeURIComponent(texto)}`;
}
