/** A API guarda telefone e CEP só com dígitos; a formatação para exibir é papel do front. */

export function formatarTelefone(digitos: string): string {
  const d = digitos.replace(/\D/g, '');
  if (d.length === 11) return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
  if (d.length === 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return digitos;
}

export function formatarCep(digitos: string): string {
  const d = digitos.replace(/\D/g, '');
  return d.length === 8 ? `${d.slice(0, 5)}-${d.slice(5)}` : digitos;
}

export function formatarCpf(digitos: string): string {
  const d = digitos.replace(/\D/g, '').slice(0, 11);
  return d
    .replace(/^(\d{3})(\d)/, '$1.$2')
    .replace(/^(\d{3})\.(\d{3})(\d)/, '$1.$2.$3')
    .replace(/\.(\d{3})(\d)/, '.$1-$2');
}

/** Máscara enquanto a pessoa digita: (11) 91234-5678. */
export function mascararTelefone(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 11);
  if (d.length <= 2) return d.length ? `(${d}` : '';
  if (d.length <= 6) return `(${d.slice(0, 2)}) ${d.slice(2)}`;
  if (d.length <= 10) return `(${d.slice(0, 2)}) ${d.slice(2, 6)}-${d.slice(6)}`;
  return `(${d.slice(0, 2)}) ${d.slice(2, 7)}-${d.slice(7)}`;
}

export function mascararCep(valor: string): string {
  const d = valor.replace(/\D/g, '').slice(0, 8);
  return d.length > 5 ? `${d.slice(0, 5)}-${d.slice(5)}` : d;
}

/** Idade legível a partir da data de nascimento (AAAA-MM-DD). */
export function idade(nascimento: string, hoje = new Date()): string {
  const [ano, mes, dia] = nascimento.split('-').map(Number);
  let meses = (hoje.getFullYear() - ano) * 12 + (hoje.getMonth() + 1 - mes);
  if (hoje.getDate() < dia) meses -= 1;
  if (meses < 1) return 'menos de 1 mês';
  if (meses < 12) return `${meses} ${meses === 1 ? 'mês' : 'meses'}`;
  const anos = Math.floor(meses / 12);
  return `${anos} ${anos === 1 ? 'ano' : 'anos'}`;
}

/** Data AAAA-MM-DD para DD/MM/AAAA, sem passar por Date (que trocaria o dia pelo fuso). */
export function formatarData(iso: string): string {
  const [ano, mes, dia] = iso.slice(0, 10).split('-');
  return `${dia}/${mes}/${ano}`;
}

/** Dia (local) de um instante, como "2026-12-23T22:10:00". Diferente de formatarData, que recebe só a data. */
export function formatarDia(instante: string): string {
  return new Date(instante).toLocaleDateString('pt-BR');
}

const MOEDA = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' });

export function formatarMoeda(valor: number): string {
  // Intl usa espaço especial (U+00A0) depois do "R$"; trocamos pelo comum para textos e testes.
  return MOEDA.format(valor).replace(/\u00a0/g, ' ');
}

/** Preço como aparece na vitrine: por unidade, ou "/kg" no granel. */
export function formatarPreco(preco: number, tipoVenda: 'UNIDADE' | 'GRANEL'): string {
  return tipoVenda === 'GRANEL' ? `${formatarMoeda(preco)}/kg` : formatarMoeda(preco);
}

/** Quantidade na unidade base para exibir: unidades, ou kg/g no granel (a API guarda gramas). */
export function formatarQuantidade(quantidade: number, tipoVenda: 'UNIDADE' | 'GRANEL'): string {
  if (tipoVenda === 'UNIDADE') return `${quantidade} un.`;
  if (Math.abs(quantidade) < 1000) return `${quantidade} g`;
  const kg = quantidade / 1000;
  return `${kg.toLocaleString('pt-BR', { maximumFractionDigits: 3 })} kg`;
}

/**
 * Converte o que a pessoa digitou para a unidade base. Granel: "1,5" (kg) vira 1500 (gramas).
 * Devolve null se não for um número positivo válido.
 */
/**
 * Lê um número digitado. Com vírgula, é o jeito brasileiro ("1.234,5"): ponto é milhar.
 * Sem vírgula, o ponto é a casa decimal ("1.5"), porque muito teclado de celular só oferece ponto.
 */
export function lerDecimal(digitado: string): number {
  const t = digitado.trim();
  if (t === '') return NaN;
  return Number(t.includes(',') ? t.replace(/\./g, '').replace(',', '.') : t);
}

export function paraUnidadeBase(digitado: string, tipoVenda: 'UNIDADE' | 'GRANEL'): number | null {
  const n = lerDecimal(digitado);
  if (!Number.isFinite(n) || n <= 0) return null;
  if (tipoVenda === 'UNIDADE') return Number.isInteger(n) ? n : null;
  return Math.round(n * 1000);
}
