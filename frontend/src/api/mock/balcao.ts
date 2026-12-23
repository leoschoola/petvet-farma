/**
 * Balcão, caixa e taxas no modo demonstração. Mesmas regras, ordem de checagem, status e
 * mensagens da API (VendaService, CaixaService, TaxaCartaoService). Mudou lá, muda aqui.
 */
import {
  calcularVenda, ErroCalculo, passaDoLimite, paraReais, totalDoItemCentavos,
} from '../../utils/venda';
import type { FormaPagamento, Perfil, TipoDesconto, TipoLancamentoCaixa } from '../tipos';
import { conferirReceita, type ClinicaDb } from './clinica';
import { hojeIso, proximoId, texto, type EstoqueDb, type Ferramentas, type LoteDb, type MovimentacaoDb } from './catalogo';

export interface CaixaDb {
  id: number; status: 'ABERTO' | 'FECHADO'; abertoPor: number; abertoEm: string; valorAbertura: number;
  fechadoPor: number | null; fechadoEm: string | null; valorEsperado: number | null; valorContado: number | null;
  diferenca: number | null; justificativa: string | null;
}
export interface LancamentoDb {
  id: number; caixaId: number; tipo: TipoLancamentoCaixa; valor: number; motivo: string; usuarioId: number; criadoEm: string;
}
export interface ItemVendaDb {
  produtoId: number; quantidade: number; precoUnitario: number; total: number; receitaConferida: boolean;
  prescricaoItemId?: number | null;
}
export interface VendaDb {
  id: number; caixaId: number; clienteId: number | null; vendedorId: number; criadoEm: string; itens: ItemVendaDb[];
  subtotal: number; desconto: number; total: number; formaPagamento: FormaPagamento; parcelas: number;
  valorRecebido: number | null; troco: number | null; taxaPercentual: number; taxaValor: number;
}
export interface TaxaDb { forma: 'DEBITO' | 'CREDITO'; parcelas: number; percentual: number }
export interface BalcaoDb { caixas: CaixaDb[]; lancamentosCaixa: LancamentoDb[]; vendas: VendaDb[]; taxas: TaxaDb[] }

/** Mesmas taxas da migração V4. */
export function semearBalcao(): BalcaoDb {
  const credito = [3.49, 5.39, 6.09, 6.79, 7.49, 8.19, 8.89, 9.59, 10.29, 10.99, 11.69, 12.39];
  return {
    caixas: [], lancamentosCaixa: [], vendas: [],
    taxas: [{ forma: 'DEBITO', parcelas: 1, percentual: 1.99 },
      ...credito.map((percentual, i) => ({ forma: 'CREDITO' as const, parcelas: i + 1, percentual }))],
  };
}

/** O que o caixa precisa saber dos pedidos: retirada de reserva paga o restante no caixa do dia (Fase 4). */
export interface RetiradaNoCaixa {
  retiradaCaixaId: number | null; retiradaForma: FormaPagamento | null; retiradaValor: number | null;
  retiradaTaxaValor: number | null;
}
type Db = EstoqueDb & BalcaoDb & ClinicaDb & { pedidos?: RetiradaNoCaixa[] };
export interface FerramentasBalcao extends Ferramentas {
  nomeCliente: (id: number) => string | null;
  /** true se o cadastro foi anonimizado: não dá para vender para ele. */
  clienteRemovido?: (id: number) => boolean;
}

export const OPERA: Perfil[] = ['DONO', 'FUNCIONARIO'];
export const FORMAS: FormaPagamento[] = ['DINHEIRO', 'PIX', 'DEBITO', 'CREDITO'];
export const moeda = (reais: number) => reais.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' }).replace(/\u00a0/g, ' ');
export const centavos = (reais: number) => Math.round(reais * 100);
export const somar = (valores: number[]) => paraReais(valores.reduce((s, v) => s + centavos(v), 0));
export const ehNumero = (v: unknown): v is number => typeof v === 'number' && Number.isFinite(v);
export const duasCasas = (v: number) => Math.abs(Math.round(v * 100) - v * 100) < 1e-6;
const diaDe = (iso: string) => new Date(iso).toLocaleDateString('sv-SE');

/** Tudo o que entrou no caixa: vendas do balcão e retiradas de reserva, como o CaixaService.resumoDoCaixa. */
function recebidos(db: Db, caixaId: number): { forma: FormaPagamento; total: number; taxa: number }[] {
  return [
    ...db.vendas.filter((v) => v.caixaId === caixaId).map((v) => ({ forma: v.formaPagamento, total: v.total, taxa: v.taxaValor })),
    ...(db.pedidos ?? []).filter((p) => p.retiradaCaixaId === caixaId && p.retiradaForma)
      .map((p) => ({ forma: p.retiradaForma as FormaPagamento, total: p.retiradaValor ?? 0, taxa: p.retiradaTaxaValor ?? 0 })),
  ];
}

function dinheiroEsperado(db: Db, c: CaixaDb): number {
  const dinheiro = recebidos(db, c.id).filter((r) => r.forma === 'DINHEIRO').map((r) => r.total);
  const lanc = db.lancamentosCaixa.filter((l) => l.caixaId === c.id);
  const sup = lanc.filter((l) => l.tipo === 'SUPRIMENTO').map((l) => l.valor);
  const san = lanc.filter((l) => l.tipo === 'SANGRIA').map((l) => -l.valor);
  return somar([c.valorAbertura, ...dinheiro, ...sup, ...san]);
}

function caixaDto(db: Db, c: CaixaDb, f: FerramentasBalcao) {
  const dono = f.quem?.perfil === 'DONO';
  const entradas = recebidos(db, c.id);
  const porForma = FORMAS.map((forma) => {
    const daForma = entradas.filter((r) => r.forma === forma);
    return { forma, quantidade: daForma.length, total: somar(daForma.map((r) => r.total)),
      taxas: dono ? somar(daForma.map((r) => r.taxa)) : null };
  }).filter((r) => r.quantidade > 0);
  const lanc = db.lancamentosCaixa.filter((l) => l.caixaId === c.id);
  const total = somar(entradas.map((r) => r.total));
  const taxas = somar(entradas.map((r) => r.taxa));
  return {
    id: c.id, status: c.status, abertoPor: f.nomeUsuario(c.abertoPor), abertoEm: c.abertoEm, valorAbertura: c.valorAbertura,
    quantidadeVendas: entradas.length, totalVendas: total, porForma,
    suprimentos: somar(lanc.filter((l) => l.tipo === 'SUPRIMENTO').map((l) => l.valor)),
    sangrias: somar(lanc.filter((l) => l.tipo === 'SANGRIA').map((l) => l.valor)),
    dinheiroEsperado: c.status === 'ABERTO' ? dinheiroEsperado(db, c) : c.valorEsperado,
    taxas: dono ? taxas : null, liquido: dono ? somar([total, -taxas]) : null,
    lancamentos: lanc.map((l) => ({ id: l.id, tipo: l.tipo, valor: l.valor, motivo: l.motivo,
      usuario: f.nomeUsuario(l.usuarioId), criadoEm: l.criadoEm })),
    fechadoPor: c.fechadoPor === null ? null : f.nomeUsuario(c.fechadoPor), fechadoEm: c.fechadoEm,
    valorContado: c.valorContado, diferenca: c.diferenca, justificativa: c.justificativa,
  };
}

function vendaDto(db: Db, v: VendaDb, f: FerramentasBalcao) {
  const dono = f.quem?.perfil === 'DONO';
  return {
    id: v.id, caixaId: v.caixaId, criadoEm: v.criadoEm, vendedor: f.nomeUsuario(v.vendedorId),
    clienteId: v.clienteId, cliente: v.clienteId === null ? null : f.nomeCliente(v.clienteId),
    itens: v.itens.map((i) => {
      const p = db.produtos.find((x) => x.id === i.produtoId);
      return { ...i, nome: p?.nome ?? '', tipoVenda: p?.tipoVenda ?? 'UNIDADE' };
    }),
    subtotal: v.subtotal, desconto: v.desconto, total: v.total, formaPagamento: v.formaPagamento, parcelas: v.parcelas,
    valorRecebido: v.valorRecebido, troco: v.troco,
    taxaPercentual: dono ? v.taxaPercentual : null, taxaValor: dono ? v.taxaValor : null,
  };
}

export function caixaDoDia(db: Pick<BalcaoDb, 'caixas'>, f: FerramentasBalcao): CaixaDb {
  const c = db.caixas.find((x) => x.status === 'ABERTO');
  if (!c) throw f.erro(422, 'nenhum caixa aberto: abra o caixa primeiro');
  if (diaDe(c.abertoEm) !== hojeIso()) {
    const [, mes, dia] = diaDe(c.abertoEm).split('-');
    throw f.erro(422, `o caixa de ${dia}/${mes} ainda está aberto: feche-o antes de continuar`);
  }
  return c;
}

/** Lotes com saldo e dentro da validade, do que vence antes ao que vence depois (sem validade por último). */
/** Lotes com saldo e dentro da validade em {@code ate} (hoje, ou o dia da retirada na reserva), FEFO. */
export function lotesVendaveis(db: EstoqueDb, produtoId: number, ate = hojeIso()): LoteDb[] {
  const hoje = ate;
  return db.lotes
    .filter((l) => l.produtoId === produtoId && l.quantidade > 0 && (!l.validade || l.validade >= hoje))
    .sort((a, b) => (a.validade ?? '9999').localeCompare(b.validade ?? '9999') || a.id - b.id);
}

function regrasValor(campo: string, v: unknown, minimo: number, obrigatorio: string): [string, boolean, string][] {
  return [
    [campo, v === null || v === undefined, obrigatorio],
    [campo, ehNumero(v) && v < minimo, minimo > 0 ? 'o valor precisa ser maior que zero' : 'o valor não pode ser negativo'],
    [campo, ehNumero(v) && !duasCasas(v), 'valor com no máximo 2 casas decimais'],
  ];
}

export async function rotearBalcao(db: Db, metodo: string, caminho: string, corpo: Record<string, unknown>,
  f: FerramentasBalcao): Promise<Response | null> {
  let m: RegExpMatchArray | null;

  // ---- Taxas (só o dono) ----
  if (caminho === '/taxas-cartao') {
    if (metodo === 'GET') {
      f.exigirPerfil('DONO');
      return f.json(200, [...db.taxas].sort((a, b) => b.forma.localeCompare(a.forma) || a.parcelas - b.parcelas));
    }
    if (metodo === 'PUT') {
      f.exigirLogin();
      const lista = Array.isArray(corpo) ? (corpo as Record<string, unknown>[]) : null;
      if (!lista || lista.length === 0) throw f.erro(400, 'envie pelo menos uma taxa');
      lista.forEach((t) => f.validar([
        [`percentual`, t.percentual == null, 'informe o percentual'],
        [`percentual`, ehNumero(t.percentual) && t.percentual < 0, 'a taxa não pode ser negativa'],
        [`percentual`, ehNumero(t.percentual) && t.percentual > 99.99, 'a taxa precisa ser menor que 100%'],
        [`percentual`, ehNumero(t.percentual) && !duasCasas(t.percentual), 'taxa com no máximo 2 casas decimais'],
        [`parcelas`, !ehNumero(t.parcelas) || t.parcelas < 1 || t.parcelas > 12, 'parcelas vão de 1 a 12'],
      ]));
      f.exigirPerfil('DONO');
      const vistas = new Set<string>();
      for (const t of lista) {
        if (t.forma !== 'DEBITO' && t.forma !== 'CREDITO') throw f.erro(422, 'taxa só existe para DEBITO ou CREDITO');
        if (t.forma === 'DEBITO' && t.parcelas !== 1) throw f.erro(422, 'débito tem só 1 parcela');
        if (vistas.has(`${t.forma}-${t.parcelas}`)) throw f.erro(422, `taxa repetida: ${t.forma} em ${t.parcelas}x`);
        vistas.add(`${t.forma}-${t.parcelas}`);
      }
      for (const t of lista) {
        const existente = db.taxas.find((x) => x.forma === t.forma && x.parcelas === t.parcelas);
        if (existente) existente.percentual = t.percentual as number;
        else db.taxas.push({ forma: t.forma as 'DEBITO' | 'CREDITO', parcelas: t.parcelas as number, percentual: t.percentual as number });
      }
      f.salvar();
      return f.json(200, [...db.taxas].sort((a, b) => b.forma.localeCompare(a.forma) || a.parcelas - b.parcelas));
    }
  }

  // ---- Caixa ----
  if (caminho === '/caixa/atual' && metodo === 'GET') {
    f.exigirPerfil(...OPERA);
    const c = db.caixas.find((x) => x.status === 'ABERTO');
    return c ? f.json(200, caixaDto(db, c, f)) : f.json(204);
  }
  if (caminho === '/caixa' && metodo === 'GET') {
    f.exigirPerfil('DONO');
    return f.json(200, [...db.caixas].sort((a, b) => b.abertoEm.localeCompare(a.abertoEm)).slice(0, 60).map((c) => ({
      id: c.id, status: c.status, abertoEm: c.abertoEm, abertoPor: f.nomeUsuario(c.abertoPor), fechadoEm: c.fechadoEm,
      diferenca: c.diferenca,
    })));
  }
  if (caminho === '/caixa/abrir' && metodo === 'POST') {
    f.exigirLogin();
    f.validar(regrasValor('valorAbertura', corpo.valorAbertura, 0, 'informe o valor de abertura'));
    const quem = f.exigirPerfil(...OPERA);
    if (db.caixas.some((c) => c.status === 'ABERTO')) throw f.erro(409, 'já existe um caixa aberto');
    const c: CaixaDb = {
      id: proximoId(db.caixas), status: 'ABERTO', abertoPor: quem.id, abertoEm: new Date().toISOString(),
      valorAbertura: corpo.valorAbertura as number, fechadoPor: null, fechadoEm: null, valorEsperado: null,
      valorContado: null, diferenca: null, justificativa: null,
    };
    db.caixas.push(c);
    f.salvar();
    return f.json(201, caixaDto(db, c, f));
  }
  if (caminho === '/caixa/lancamentos' && metodo === 'POST') {
    f.exigirLogin();
    f.validar([
      ['tipo', corpo.tipo !== 'SANGRIA' && corpo.tipo !== 'SUPRIMENTO', 'informe o tipo: SANGRIA ou SUPRIMENTO'],
      ...regrasValor('valor', corpo.valor, 0.01, 'informe o valor'),
      ['motivo', !texto(corpo.motivo), 'informe o motivo'],
      ['motivo', texto(corpo.motivo).length > 200, 'no máximo 200 caracteres'],
    ]);
    const quem = f.exigirPerfil(...OPERA);
    const c = caixaDoDia(db, f);
    const valor = corpo.valor as number;
    if (corpo.tipo === 'SANGRIA') {
      const naGaveta = dinheiroEsperado(db, c);
      if (centavos(valor) > centavos(naGaveta)) throw f.erro(422, `sangria maior que o dinheiro no caixa: há ${moeda(naGaveta)}`);
    }
    db.lancamentosCaixa.push({ id: proximoId(db.lancamentosCaixa), caixaId: c.id, tipo: corpo.tipo as TipoLancamentoCaixa,
      valor, motivo: texto(corpo.motivo), usuarioId: quem.id, criadoEm: new Date().toISOString() });
    f.salvar();
    return f.json(201, caixaDto(db, c, f));
  }
  if (caminho === '/caixa/fechar' && metodo === 'POST') {
    f.exigirLogin();
    f.validar([
      ...regrasValor('valorContado', corpo.valorContado, 0, 'informe quanto dinheiro foi contado'),
      ['justificativa', texto(corpo.justificativa).length > 200, 'no máximo 200 caracteres'],
    ]);
    const quem = f.exigirPerfil(...OPERA);
    const c = db.caixas.find((x) => x.status === 'ABERTO');
    if (!c) throw f.erro(422, 'nenhum caixa aberto');
    const esperado = dinheiroEsperado(db, c);
    const contado = corpo.valorContado as number;
    const diferenca = paraReais(centavos(contado) - centavos(esperado));
    const justificativa = texto(corpo.justificativa) || null;
    if (diferenca !== 0 && !justificativa) {
      throw f.erro(422, `o dinheiro contado difere do esperado em ${moeda(diferenca)}: explique a diferença`);
    }
    Object.assign(c, { status: 'FECHADO', fechadoPor: quem.id, fechadoEm: new Date().toISOString(), valorEsperado: esperado,
      valorContado: contado, diferenca, justificativa });
    f.salvar();
    return f.json(200, caixaDto(db, c, f));
  }
  if ((m = caminho.match(/^\/caixa\/(\d+)(\/vendas)?$/)) && metodo === 'GET') {
    f.exigirPerfil(...OPERA);
    const id = Number(m[1]);
    if (m[2]) {
      return f.json(200, db.vendas.filter((v) => v.caixaId === id).sort((a, b) => b.id - a.id).map((v) => ({
        id: v.id, criadoEm: v.criadoEm, vendedor: f.nomeUsuario(v.vendedorId),
        cliente: v.clienteId === null ? null : f.nomeCliente(v.clienteId), total: v.total, formaPagamento: v.formaPagamento,
        parcelas: v.parcelas,
      })));
    }
    const c = db.caixas.find((x) => x.id === id);
    if (!c) throw f.erro(404, 'caixa não encontrado');
    return f.json(200, caixaDto(db, c, f));
  }

  // ---- Vendas ----
  if ((m = caminho.match(/^\/vendas\/(\d+)$/)) && metodo === 'GET') {
    f.exigirPerfil(...OPERA);
    const v = db.vendas.find((x) => x.id === Number(m![1]));
    if (!v) throw f.erro(404, 'venda não encontrada');
    return f.json(200, vendaDto(db, v, f));
  }
  if (caminho === '/vendas' && metodo === 'POST') {
    f.exigirLogin();
    const itens = Array.isArray(corpo.itens) ? (corpo.itens as Record<string, unknown>[]) : [];
    f.validar([
      ['itens', itens.length === 0, 'a venda precisa de pelo menos um item'],
      ['itens', itens.length > 100, 'no máximo 100 itens por venda'],
      ['formaPagamento', !FORMAS.includes(corpo.formaPagamento as FormaPagamento), 'informe a forma de pagamento'],
      ['parcelas', corpo.parcelas != null && (!ehNumero(corpo.parcelas) || corpo.parcelas < 1 || corpo.parcelas > 12), 'parcelas vão de 1 a 12'],
      ['descontoValor', ehNumero(corpo.descontoValor) && !duasCasas(corpo.descontoValor), 'desconto com no máximo 2 casas decimais'],
      ['valorRecebido', ehNumero(corpo.valorRecebido) && !duasCasas(corpo.valorRecebido), 'valor com no máximo 2 casas decimais'],
      ...itens.flatMap((it, i): [string, boolean, string][] => [
        [`itens[${i}].produtoId`, it.produtoId == null, 'informe o produto'],
        [`itens[${i}].quantidade`, it.quantidade == null, 'informe a quantidade'],
        [`itens[${i}].quantidade`, ehNumero(it.quantidade) && it.quantidade <= 0, 'a quantidade precisa ser maior que zero'],
        [`itens[${i}].quantidade`, ehNumero(it.quantidade) && it.quantidade > 10_000_000, 'quantidade grande demais, confira'],
      ]),
    ]);
    const quem = f.exigirPerfil(...OPERA);
    const caixa = caixaDoDia(db, f);

    const ids = new Set<number>();
    for (const it of itens) {
      if (ids.has(it.produtoId as number)) throw f.erro(422, 'o mesmo produto aparece duas vezes: junte as quantidades');
      ids.add(it.produtoId as number);
    }
    const produtos = itens.map((it) => db.produtos.find((p) => p.id === it.produtoId));
    if (produtos.some((p) => !p)) throw f.erro(422, 'produto não encontrado');

    const totais: number[] = [];
    const lotesPorItem: LoteDb[][] = [];
    itens.forEach((it, i) => {
      const p = produtos[i]!;
      const qtd = it.quantidade as number;
      if (!p.ativo) throw f.erro(422, `o produto ${p.nome} está inativo`);
      const receita = conferirReceita(db, it, p, (corpo.clienteId as number | null | undefined) ?? null, f);
      if (!receita && p.controlado) {
        throw f.erro(422, `o produto ${p.nome} é controlado: só sai com a receita da veterinária no sistema`);
      }
      if (!receita && p.exigeReceita && it.receitaConferida !== true) {
        throw f.erro(422, `o produto ${p.nome} exige receita: confira a receita antes de vender`);
      }
      const total = totalDoItemCentavos(p.preco, qtd, p.tipoVenda);
      if (total <= 0) throw f.erro(422, `quantidade pequena demais de ${p.nome}`);
      const lotes = lotesVendaveis(db, p.id);
      const disponivel = lotes.reduce((s, l) => s + l.quantidade, 0);
      if (disponivel < qtd) {
        throw f.erro(422, `estoque insuficiente de ${p.nome}: há ${disponivel} ${p.tipoVenda === 'GRANEL' ? 'g' : 'un.'}`);
      }
      totais.push(total);
      lotesPorItem.push(lotes);
    });

    const forma = corpo.formaPagamento as FormaPagamento;
    const parcelas = (corpo.parcelas as number | null | undefined) ?? 1;
    if (forma !== 'CREDITO' && parcelas !== 1) throw f.erro(422, 'parcelas só no crédito');
    const taxaPercentual = forma === 'DEBITO' || forma === 'CREDITO'
      ? db.taxas.find((t) => t.forma === forma && t.parcelas === parcelas)?.percentual ?? 0 : 0;
    let r;
    try {
      r = calcularVenda(totais, (corpo.descontoTipo as TipoDesconto | null) ?? null,
        ehNumero(corpo.descontoValor) ? corpo.descontoValor : null, forma,
        ehNumero(corpo.valorRecebido) ? corpo.valorRecebido : null, taxaPercentual);
    } catch (e) {
      if (e instanceof ErroCalculo) throw f.erro(422, e.message);
      throw e;
    }
    if (quem.perfil !== 'DONO' && r.desconto > 0 && passaDoLimite(r.subtotal, r.desconto)) {
      throw f.erro(422, 'desconto acima de 10% só com o dono');
    }
    const clienteId = (corpo.clienteId as number | null | undefined) ?? null;
    if (clienteId !== null && (f.nomeCliente(clienteId) === null || f.clienteRemovido?.(clienteId))) throw f.erro(422, 'cliente não encontrado');

    const agora = new Date().toISOString();
    const venda: VendaDb = {
      id: proximoId(db.vendas), caixaId: caixa.id, clienteId, vendedorId: quem.id, criadoEm: agora,
      itens: itens.map((it, i) => ({ produtoId: it.produtoId as number, quantidade: it.quantidade as number,
        precoUnitario: produtos[i]!.preco, total: paraReais(totais[i]), receitaConferida: it.receitaConferida === true || it.prescricaoItemId != null,
        prescricaoItemId: (it.prescricaoItemId as number | null | undefined) ?? null })),
      subtotal: paraReais(r.subtotal), desconto: paraReais(r.desconto), total: paraReais(r.total), formaPagamento: forma,
      parcelas, valorRecebido: r.valorRecebido === null ? null : paraReais(r.valorRecebido),
      troco: r.troco === null ? null : paraReais(r.troco), taxaPercentual, taxaValor: paraReais(r.taxa),
    };
    db.vendas.push(venda);
    itens.forEach((it, i) => {
      let falta = it.quantidade as number;
      for (const lote of lotesPorItem[i]) {
        if (falta === 0) break;
        const tirar = Math.min(falta, lote.quantidade);
        lote.quantidade -= tirar;
        const mov: MovimentacaoDb = { id: proximoId(db.movimentacoes), produtoId: lote.produtoId, loteId: lote.id, tipo: 'VENDA',
          quantidade: -tirar, custoUnitario: null, motivo: `venda #${venda.id}`, usuarioId: quem.id, criadoEm: agora };
        db.movimentacoes.push(mov);
        falta -= tirar;
      }
    });
    f.salvar();
    return f.json(201, vendaDto(db, venda, f));
  }

  return null;
}
