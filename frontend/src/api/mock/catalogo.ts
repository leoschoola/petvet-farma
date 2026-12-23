/**
 * Rotas de catálogo e estoque do modo demonstração. Mesmas regras, status e mensagens da API
 * (CatalogoService, EstoqueService, ImagemProdutoService). Mudou lá, muda aqui.
 */
import { gtinValido } from '../../utils/gtin';
import { totalDoItemCentavos } from '../../utils/venda';
import type { Categoria, Especie, Perfil, TipoMovimentacao, TipoVenda } from '../tipos';
import { guardarImagemMock, temImagemMock } from './imagens';


export interface ProdutoDb {
  id: number; nome: string; descricao: string | null; categoriaId: number; codigoBarras: string | null;
  especie: Especie | null; tipoVenda: TipoVenda; preco: number; exigeReceita: boolean; controlaValidade: boolean;
  estoqueMinimo: number; ativo: boolean; controlado: boolean;
}
export interface LoteDb { id: number; produtoId: number; codigo: string; validade: string | null; quantidade: number }
export interface MovimentacaoDb {
  id: number; produtoId: number; loteId: number; tipo: TipoMovimentacao; quantidade: number;
  custoUnitario: number | null; motivo: string | null; usuarioId: number; criadoEm: string;
  /** Só nas movimentações PEDIDO e DEVOLUCAO_PEDIDO (Fase 4). */
  pedidoId?: number;
}
export interface EstoqueDb { produtos: ProdutoDb[]; lotes: LoteDb[]; movimentacoes: MovimentacaoDb[] }

/** Mesmas categorias da migração V3 (ids na ordem do INSERT). */
export const CATEGORIAS: Categoria[] = [
  { id: 1, nome: 'Ração' }, { id: 2, nome: 'Petiscos' }, { id: 3, nome: 'Higiene' }, { id: 4, nome: 'Acessórios' },
  { id: 5, nome: 'Brinquedos' }, { id: 6, nome: 'Antipulgas e vermífugos' }, { id: 7, nome: 'Medicamentos' },
];

export const SEM_LOTE = 'SEM-LOTE';
export const hojeIso = () => new Date().toLocaleDateString('sv-SE');
const somarDias = (dias: number) => {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return d.toLocaleDateString('sv-SE');
};
const diasAte = (iso: string) => Math.round((Date.parse(iso) - Date.parse(hojeIso())) / 86_400_000);

/** Mesma carga do R__dados_demo_catalogo.sql. O dono (id 1) aparece como autor da carga. */
export function semearEstoque(): EstoqueDb {
  const p = (id: number, nome: string, categoriaId: number, codigoBarras: string | null, especie: Especie | null,
    tipoVenda: TipoVenda, preco: number, controlaValidade: boolean, estoqueMinimo: number, exigeReceita = false,
    descricao: string | null = null): ProdutoDb => ({
    id, nome, descricao, categoriaId, codigoBarras, especie, tipoVenda, preco, exigeReceita, controlaValidade,
    estoqueMinimo, ativo: true, controlado: false,
  });
  const produtos = [
    p(1, 'Ração Premium Cães Adultos 15 kg', 1, '7891000000014', 'CAO', 'UNIDADE', 189.9, false, 3, false, 'Frango e arroz, sem corantes.'),
    p(2, 'Ração a granel Cães Adultos', 1, null, 'CAO', 'GRANEL', 24.9, false, 5000, false, 'Vendida por peso. Preço por quilo.'),
    p(3, 'Ração a granel Gatos Castrados', 1, null, 'GATO', 'GRANEL', 32, false, 3000, false, 'Vendida por peso. Preço por quilo.'),
    p(4, 'Bifinho sabor carne 65 g', 2, '7891000000021', 'CAO', 'UNIDADE', 8.9, false, 10),
    p(5, 'Antipulgas comprimido cães 10 a 20 kg', 6, '7891000000038', 'CAO', 'UNIDADE', 89.9, true, 4, false, 'Proteção por 30 dias.'),
    p(6, 'Vermífugo gatos 2 comprimidos', 6, '7891000000045', 'GATO', 'UNIDADE', 34.5, true, 4),
    p(7, 'Amoxicilina veterinária 250 mg', 7, '7891000000052', null, 'UNIDADE', 46, true, 2, true, 'Antibiótico. Venda com receita.'),
    p(8, 'Coleira ajustável tamanho M', 4, '7891000000069', null, 'UNIDADE', 29.9, false, 2),
    p(9, 'Areia higiênica 4 kg', 3, '7891000000076', 'GATO', 'UNIDADE', 22.9, false, 6),
    p(10, 'Bolinha com guizo', 5, '7891000000083', 'GATO', 'UNIDADE', 9.9, false, 5),
    // Do R__dados_demo_clinica.sql: remédio controlado, só com a receita da veterinária no sistema.
    { ...p(11, 'Tramadol veterinário 12 mg', 7, '7891000000090', null, 'UNIDADE', 38, true, 2, true,
      'Analgésico controlado. Só com a receita da veterinária no sistema.'), controlado: true },
  ];
  const cargas: [number, string, string | null, number][] = [
    [1, SEM_LOTE, null, 8], [2, SEM_LOTE, null, 32000], [3, SEM_LOTE, null, 2500], [4, SEM_LOTE, null, 40],
    [5, 'AP2301', somarDias(20), 3], [5, 'AP2405', somarDias(240), 10], [6, 'VG118', somarDias(-5), 2],
    [6, 'VG131', somarDias(400), 6], [7, 'AMX77', somarDias(90), 5], [8, SEM_LOTE, null, 7], [9, SEM_LOTE, null, 4],
    [11, 'TR501', somarDias(300), 6],
  ];
  const lotes: LoteDb[] = cargas.map(([produtoId, codigo, validade, quantidade], i) => ({ id: i + 1, produtoId, codigo, validade, quantidade }));
  const agora = new Date().toISOString();
  const movimentacoes: MovimentacaoDb[] = lotes.map((l) => ({
    id: l.id, produtoId: l.produtoId, loteId: l.id, tipo: 'ENTRADA', quantidade: l.quantidade, custoUnitario: null,
    motivo: 'carga inicial (demo)', usuarioId: 1, criadoEm: agora,
  }));
  return { produtos, lotes, movimentacoes };
}

/** O que o servidor mock empresta para estas rotas (evita import circular). */
export interface Ferramentas {
  erro: (status: number, mensagem: string) => Error;
  json: (status: number, corpo?: unknown) => Response;
  validar: (regras: [string, boolean, string][]) => void;
  exigirLogin: () => { id: number; perfil: Perfil };
  exigirPerfil: (...perfis: Perfil[]) => { id: number; perfil: Perfil };
  quem: { id: number; perfil: Perfil; nome: string } | null;
  nomeUsuario: (id: number) => string;
  salvar: () => void;
}

const BRANCO = 'não deve estar em branco';
const NULO = 'não deve ser nulo';
export const texto = (v: unknown) => (typeof v === 'string' ? v.trim() : '');
export const proximoId = (lista: { id: number }[]) => lista.reduce((max, x) => Math.max(max, x.id), 0) + 1;
const EQUIPE: Perfil[] = ['DONO', 'FUNCIONARIO', 'VETERINARIO'];
const MOVIMENTA: Perfil[] = ['DONO', 'FUNCIONARIO'];
const MAX_QTD = 10_000_000;

function saldo(db: EstoqueDb, produtoId: number) {
  return db.lotes.filter((l) => l.produtoId === produtoId).reduce((s, l) => s + l.quantidade, 0);
}

/** Como na API: estoque mínimo só para a equipe; disponível só conta lote dentro da validade. */
function produtoDto(db: EstoqueDb, p: ProdutoDb, paraEquipe: boolean) {
  const hoje = hojeIso();
  return {
    id: p.id, nome: p.nome, descricao: p.descricao, categoria: CATEGORIAS.find((c) => c.id === p.categoriaId),
    codigoBarras: p.codigoBarras, especie: p.especie, tipoVenda: p.tipoVenda, preco: p.preco, exigeReceita: p.exigeReceita,
    controlaValidade: p.controlaValidade, controlado: p.controlado, estoqueMinimo: paraEquipe ? p.estoqueMinimo : null, ativo: p.ativo,
    temImagem: temImagemMock(p.id),
    disponivel: db.lotes.some((l) => l.produtoId === p.id && l.quantidade > 0 && (!l.validade || l.validade >= hoje)),
  };
}

function itemDto(db: EstoqueDb, p: ProdutoDb) {
  const s = saldo(db, p.id);
  const validades = db.lotes.filter((l) => l.produtoId === p.id && l.quantidade > 0 && l.validade).map((l) => l.validade as string).sort();
  return {
    produtoId: p.id, nome: p.nome, categoria: CATEGORIAS.find((c) => c.id === p.categoriaId)?.nome ?? '',
    tipoVenda: p.tipoVenda, saldo: s, estoqueMinimo: p.estoqueMinimo, abaixoDoMinimo: s < p.estoqueMinimo,
    proximaValidade: validades[0] ?? null, ativo: p.ativo,
  };
}

/** ORDER BY nome, como o Postgres (aqui pela regra do português). */
const porNome = <T extends { nome: string }>(a: T, b: T) => a.nome.localeCompare(b.nome, 'pt-BR');

function buscar(db: EstoqueDb, termo: string, categoriaId: number | null, somenteAtivos: boolean) {
  const t = termo.toLowerCase();
  return db.produtos
    .filter((p) => !somenteAtivos || p.ativo)
    .filter((p) => categoriaId === null || p.categoriaId === categoriaId)
    .filter((p) => p.nome.toLowerCase().includes(t) || p.codigoBarras === termo)
    .sort(porNome);
}

function regrasProduto(c: Record<string, unknown>): [string, boolean, string][] {
  const preco = c.preco;
  const codigo = texto(c.codigoBarras);
  const precoNumero = typeof preco === 'number' ? preco : Number.NaN;
  return [
    ['nome', !texto(c.nome), BRANCO],
    ['categoriaId', c.categoriaId == null, NULO],
    ['tipoVenda', !c.tipoVenda, NULO],
    ['preco', preco == null, NULO],
    ['preco', preco != null && !(precoNumero >= 0.01), 'o preço precisa ser maior que zero'],
    ['preco', preco != null && precoNumero >= 0.01 && Math.abs(Math.round(precoNumero * 100) - precoNumero * 100) > 1e-6, 'o preço aceita no máximo 2 casas decimais'],
    ['codigoBarras', !!codigo && !gtinValido(codigo), 'código de barras inválido'],
    ['estoqueMinimo', typeof c.estoqueMinimo === 'number' && c.estoqueMinimo < 0, 'deve ser maior ou igual a 0'],
  ];
}

export async function rotearCatalogo(db: EstoqueDb, metodo: string, caminho: string, busca: URLSearchParams,
  corpo: Record<string, unknown>, arquivo: File | null, f: Ferramentas): Promise<Response | null> {
  let m: RegExpMatchArray | null;
  const ehEquipe = !!f.quem && EQUIPE.includes(f.quem.perfil);

  if (caminho === '/categorias' && metodo === 'GET') return f.json(200, [...CATEGORIAS].sort(porNome));

  if (caminho === '/produtos' && metodo === 'GET') {
    const incluirInativos = busca.get('incluirInativos') === 'true' && ehEquipe;
    const categoria = busca.get('categoriaId');
    return f.json(200, buscar(db, (busca.get('busca') ?? '').trim(), categoria ? Number(categoria) : null, !incluirInativos)
      .map((p) => produtoDto(db, p, ehEquipe)));
  }

  if ((m = caminho.match(/^\/produtos\/codigo\/(.+)$/)) && metodo === 'GET') {
    f.exigirPerfil(...EQUIPE);
    const p = db.produtos.find((x) => x.codigoBarras === decodeURIComponent(m![1]).trim());
    if (!p) throw f.erro(404, 'nenhum produto com esse código de barras');
    return f.json(200, produtoDto(db, p, ehEquipe));
  }

  if ((m = caminho.match(/^\/produtos\/(\d+)\/preco$/)) && metodo === 'GET') {
    const quantidade = Number(busca.get('quantidade'));
    if (busca.get('quantidade') === null) throw f.erro(400, 'parâmetro obrigatório ausente: quantidade');
    if (!Number.isInteger(quantidade)) throw f.erro(400, 'valor inválido para o parâmetro quantidade');
    if (quantidade <= 0) throw f.erro(422, 'a quantidade precisa ser maior que zero');
    const p = db.produtos.find((x) => x.id === Number(m![1]));
    if (!p || (!p.ativo && !ehEquipe)) throw f.erro(404, 'produto não encontrado');
    // Centavos inteiros: evita o erro de ponto flutuante e arredonda meio centavo para cima (HALF_UP).
    const centavos = totalDoItemCentavos(p.preco, quantidade, p.tipoVenda);
    return f.json(200, { produtoId: p.id, quantidade, total: centavos / 100 });
  }

  if ((m = caminho.match(/^\/produtos\/(\d+)\/imagem$/))) {
    const id = Number(m[1]);
    if (metodo === 'PUT') {
      f.exigirPerfil(...MOVIMENTA);
      if (!db.produtos.some((p) => p.id === id)) throw f.erro(404, 'produto não encontrado');
      if (!arquivo) throw f.erro(400, 'arquivo obrigatório ausente: arquivo');
      if (arquivo.size > 2 * 1024 * 1024) throw f.erro(413, 'arquivo grande demais');
      const bytes = new Uint8Array(await arquivo.arrayBuffer());
      if (bytes.length === 0) throw f.erro(422, 'envie uma imagem');
      if (bytes.length > 1024 * 1024) throw f.erro(422, 'a imagem pode ter no máximo 1 MB');
      const tipo = detectarTipo(bytes);
      if (!tipo) throw f.erro(422, 'a imagem precisa ser JPEG, PNG ou WebP');
      const dataUrl = `data:${tipo};base64,${base64(bytes)}`;
      if (!guardarImagemMock(id, dataUrl)) throw f.erro(422, 'sem espaço na demonstração para essa imagem');
      return f.json(204);
    }
  }

  if ((m = caminho.match(/^\/produtos\/(\d+)$/))) {
    const p = db.produtos.find((x) => x.id === Number(m![1]));
    if (metodo === 'GET') {
      if (!p || (!p.ativo && !ehEquipe)) throw f.erro(404, 'produto não encontrado');
      return f.json(200, produtoDto(db, p, ehEquipe));
    }
    if (metodo === 'PUT') {
      // Ordem da API: login (filtro) → @Valid do corpo (400) → @PreAuthorize (403) → service.
      f.exigirLogin();
      f.validar(regrasProduto(corpo));
      f.exigirPerfil(...MOVIMENTA);
      if (!p) throw f.erro(404, 'produto não encontrado');
      const codigo = texto(corpo.codigoBarras) || null;
      if (codigo && db.produtos.some((x) => x.codigoBarras === codigo && x.id !== p.id)) {
        throw f.erro(409, 'já existe um produto com esse código de barras');
      }
      if (corpo.tipoVenda !== p.tipoVenda) throw f.erro(422, 'o tipo de venda não muda depois do cadastro, crie outro produto');
      if (!CATEGORIAS.some((c) => c.id === corpo.categoriaId)) throw f.erro(422, 'categoria não encontrada');
      // Ausente no JSON = mantém como está; tirar da lista de controlados é só do dono.
      const controlado = typeof corpo.controlado === 'boolean' ? corpo.controlado : p.controlado;
      if (p.controlado && !controlado && f.quem?.perfil !== 'DONO') {
        throw f.erro(403, 'só o dono pode tirar um remédio da lista de controlados');
      }
      const novoCorpo = { ...corpo, controlado };
      regraControlado(novoCorpo, f);
      Object.assign(p, dadosProduto(novoCorpo), { ativo: typeof corpo.ativo === 'boolean' ? corpo.ativo : p.ativo });
      f.salvar();
      return f.json(200, produtoDto(db, p, ehEquipe));
    }
  }

  if (caminho === '/produtos' && metodo === 'POST') {
    f.exigirLogin();
    f.validar(regrasProduto(corpo));
    f.exigirPerfil(...MOVIMENTA);
    const codigo = texto(corpo.codigoBarras) || null;
    if (codigo && db.produtos.some((x) => x.codigoBarras === codigo)) throw f.erro(409, 'já existe um produto com esse código de barras');
    if (!CATEGORIAS.some((c) => c.id === corpo.categoriaId)) throw f.erro(422, 'categoria não encontrada');
    regraControlado(corpo, f);
    const novo: ProdutoDb = { id: proximoId(db.produtos), ...dadosProduto(corpo), tipoVenda: corpo.tipoVenda as TipoVenda, ativo: true };
    db.produtos.push(novo);
    f.salvar();
    return f.json(201, produtoDto(db, novo, ehEquipe));
  }

  if (!caminho.startsWith('/estoque')) return null;

  // Daqui para baixo, tudo é da equipe (como o @PreAuthorize da classe EstoqueController).
  // Nas rotas com corpo, o @Valid roda antes do @PreAuthorize, então a checagem de perfil vem depois.
  f.exigirLogin();
  if (metodo === 'GET') f.exigirPerfil(...EQUIPE);

  if (caminho === '/estoque' && metodo === 'GET') {
    const categoria = busca.get('categoriaId');
    return f.json(200, buscar(db, (busca.get('busca') ?? '').trim(), categoria ? Number(categoria) : null, false).map((p) => itemDto(db, p)));
  }

  if ((m = caminho.match(/^\/estoque\/produtos\/(\d+)$/)) && metodo === 'GET') {
    const p = db.produtos.find((x) => x.id === Number(m![1]));
    if (!p) throw f.erro(404, 'produto não encontrado');
    return f.json(200, detalhe(db, p, f));
  }

  if (caminho === '/estoque/alertas' && metodo === 'GET') {
    const dias = Number(busca.get('dias') ?? 30);
    if (!Number.isInteger(dias)) throw f.erro(400, 'valor inválido para o parâmetro dias');
    if (dias < 0 || dias > 365) throw f.erro(422, 'dias deve estar entre 0 e 365');
    const limite = somarDias(dias);
    const validade = db.lotes
      .filter((l) => l.quantidade > 0 && l.validade && l.validade <= limite && db.produtos.find((p) => p.id === l.produtoId)?.ativo)
      .sort((a, b) => (a.validade as string).localeCompare(b.validade as string))
      .map((l) => ({
        produtoId: l.produtoId, produto: db.produtos.find((p) => p.id === l.produtoId)?.nome,
        tipoVenda: db.produtos.find((p) => p.id === l.produtoId)?.tipoVenda, loteId: l.id, lote: l.codigo,
        validade: l.validade, dias: diasAte(l.validade as string), quantidade: l.quantidade,
      }));
    const reposicao = buscar(db, '', null, false).map((p) => itemDto(db, p)).filter((i) => i.ativo && i.abaixoDoMinimo);
    return f.json(200, { validade, reposicao });
  }

  if (caminho === '/estoque/entradas' && metodo === 'POST') {
    const qtd = corpo.quantidade;
    f.validar([
      ['produtoId', corpo.produtoId == null, NULO],
      ['quantidade', qtd == null, NULO],
      ['quantidade', typeof qtd === 'number' && qtd <= 0, 'deve ser maior que 0'],
      ['quantidade', typeof qtd === 'number' && qtd > MAX_QTD, 'quantidade grande demais, confira'],
      ['custoUnitario', typeof corpo.custoUnitario === 'number' && corpo.custoUnitario < 0, 'deve ser maior que ou igual a 0.00'],
    ]);
    const quem = f.exigirPerfil(...MOVIMENTA);
    const p = db.produtos.find((x) => x.id === corpo.produtoId);
    if (!p) throw f.erro(404, 'produto não encontrado');
    if (!p.ativo) throw f.erro(422, 'produto inativo, reative antes de dar entrada');
    const tipo = (corpo.tipo as TipoMovimentacao | undefined) ?? 'ENTRADA';
    if (tipo !== 'ENTRADA' && tipo !== 'AJUSTE_POSITIVO') throw f.erro(422, 'entrada aceita só ENTRADA ou AJUSTE_POSITIVO');
    const motivo = texto(corpo.motivo) || null;
    if (tipo === 'AJUSTE_POSITIVO' && !motivo) throw f.erro(422, 'ajuste precisa de motivo');
    const lote = loteDaEntrada(db, p, texto(corpo.lote) || null, texto(corpo.validade) || null, tipo, f);
    movimentar(db, lote, tipo, qtd as number, typeof corpo.custoUnitario === 'number' ? corpo.custoUnitario : null, motivo, quem.id);
    f.salvar();
    return f.json(201, detalhe(db, p, f));
  }

  if (caminho === '/estoque/baixas' && metodo === 'POST') {
    const qtd = corpo.quantidade;
    f.validar([
      ['produtoId', corpo.produtoId == null, NULO],
      ['quantidade', qtd == null, NULO],
      ['quantidade', typeof qtd === 'number' && qtd <= 0, 'deve ser maior que 0'],
      ['quantidade', typeof qtd === 'number' && qtd > MAX_QTD, 'quantidade grande demais, confira'],
      ['tipo', !corpo.tipo, NULO],
      ['motivo', !texto(corpo.motivo), BRANCO],
    ]);
    const quem = f.exigirPerfil(...MOVIMENTA);
    const tipo = corpo.tipo as TipoMovimentacao;
    if (tipo !== 'AJUSTE_NEGATIVO' && tipo !== 'PERDA') throw f.erro(422, 'baixa aceita só AJUSTE_NEGATIVO ou PERDA');
    const p = db.produtos.find((x) => x.id === corpo.produtoId);
    if (!p) throw f.erro(404, 'produto não encontrado');
    const motivo = texto(corpo.motivo);
    const quantidade = qtd as number;
    if (corpo.loteId != null) {
      const lote = db.lotes.find((l) => l.id === corpo.loteId && l.produtoId === p.id);
      if (!lote) throw f.erro(422, 'lote não encontrado neste produto');
      if (lote.quantidade < quantidade) throw f.erro(422, `estoque insuficiente no lote ${lote.codigo}: há ${lote.quantidade}`);
      movimentar(db, lote, tipo, quantidade, null, motivo, quem.id);
    } else {
      const fefo = db.lotes.filter((l) => l.produtoId === p.id && l.quantidade > 0)
        .sort((a, b) => (a.validade ?? '9999').localeCompare(b.validade ?? '9999') || a.id - b.id);
      const total = fefo.reduce((s, l) => s + l.quantidade, 0);
      if (total < quantidade) throw f.erro(422, `estoque insuficiente: há ${total}`);
      let falta = quantidade;
      for (const lote of fefo) {
        if (falta === 0) break;
        const tirar = Math.min(falta, lote.quantidade);
        movimentar(db, lote, tipo, tirar, null, motivo, quem.id);
        falta -= tirar;
      }
    }
    f.salvar();
    return f.json(201, detalhe(db, p, f));
  }

  return null;
}

function regraControlado(c: Record<string, unknown>, f: Ferramentas) {
  if (c.controlado === true && c.exigeReceita !== true) {
    throw f.erro(422, 'remédio controlado precisa estar marcado como "exige receita"');
  }
}

function dadosProduto(c: Record<string, unknown>) {
  return {
    nome: texto(c.nome), descricao: texto(c.descricao) || null, categoriaId: c.categoriaId as number,
    codigoBarras: texto(c.codigoBarras) || null, especie: (c.especie as Especie | null) ?? null, preco: c.preco as number,
    exigeReceita: c.exigeReceita === true, controlaValidade: c.controlaValidade === true,
    controlado: c.controlado === true,
    estoqueMinimo: typeof c.estoqueMinimo === 'number' ? c.estoqueMinimo : 0,
  };
}

function loteDaEntrada(db: EstoqueDb, p: ProdutoDb, codigoInformado: string | null, validadeInformada: string | null,
  tipo: TipoMovimentacao, f: Ferramentas): LoteDb {
  let codigo = codigoInformado;
  let validade = validadeInformada;
  if (p.controlaValidade) {
    if (!codigo || !validade) throw f.erro(422, 'este produto controla validade: informe lote e validade');
  } else if (!codigo) {
    codigo = SEM_LOTE;
    validade = null;
  }
  // Recontagem (AJUSTE_POSITIVO) pode achar unidades de lote vencido; compra nova não.
  if (tipo === 'ENTRADA' && validade && validade < hojeIso()) throw f.erro(422, 'a validade já passou, confira a data');
  const final = (codigo as string).toUpperCase();
  const existente = db.lotes.find((l) => l.produtoId === p.id && l.codigo === final);
  if (existente) {
    if (validade && validade !== existente.validade) throw f.erro(422, `o lote ${final} já existe com outra validade`);
    return existente;
  }
  const novo: LoteDb = { id: proximoId(db.lotes), produtoId: p.id, codigo: final, validade, quantidade: 0 };
  db.lotes.push(novo);
  return novo;
}

/** Igual ao construtor de MovimentacaoEstoque: cria a linha e aplica no lote, juntos. */
function movimentar(db: EstoqueDb, lote: LoteDb, tipo: TipoMovimentacao, quantidade: number, custo: number | null,
  motivo: string | null, usuarioId: number) {
  const sinal = tipo === 'ENTRADA' || tipo === 'AJUSTE_POSITIVO' ? 1 : -1;
  lote.quantidade += sinal * quantidade;
  db.movimentacoes.push({
    id: proximoId(db.movimentacoes), produtoId: lote.produtoId, loteId: lote.id, tipo, quantidade: sinal * quantidade,
    custoUnitario: custo, motivo, usuarioId, criadoEm: new Date().toISOString(),
  });
}

function detalhe(db: EstoqueDb, p: ProdutoDb, f: Ferramentas) {
  const mostrarCusto = f.quem?.perfil === 'DONO';
  const lotes = db.lotes.filter((l) => l.produtoId === p.id)
    .sort((a, b) => (a.validade ?? '9999').localeCompare(b.validade ?? '9999') || a.id - b.id);
  return {
    produto: produtoDto(db, p, true),
    saldo: lotes.reduce((s, l) => s + l.quantidade, 0),
    lotes: lotes.filter((l) => l.quantidade > 0).map((l) => ({ id: l.id, codigo: l.codigo, validade: l.validade, quantidade: l.quantidade })),
    movimentacoes: db.movimentacoes.filter((x) => x.produtoId === p.id)
      .sort((a, b) => b.criadoEm.localeCompare(a.criadoEm) || b.id - a.id).slice(0, 50)
      .map((x) => ({
        id: x.id, tipo: x.tipo, quantidade: x.quantidade, lote: db.lotes.find((l) => l.id === x.loteId)?.codigo ?? '',
        custoUnitario: mostrarCusto ? x.custoUnitario : null, motivo: x.motivo, usuario: f.nomeUsuario(x.usuarioId),
        criadoEm: x.criadoEm,
      })),
  };
}

function detectarTipo(b: Uint8Array): string | null {
  if (b.length >= 3 && b[0] === 0xff && b[1] === 0xd8 && b[2] === 0xff) return 'image/jpeg';
  if (b.length >= 8 && [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a].every((v, i) => b[i] === v)) return 'image/png';
  if (b.length >= 12 && String.fromCharCode(...b.slice(0, 4)) === 'RIFF' && String.fromCharCode(...b.slice(8, 12)) === 'WEBP') return 'image/webp';
  return null;
}

function base64(bytes: Uint8Array): string {
  let binario = '';
  for (let i = 0; i < bytes.length; i += 0x8000) binario += String.fromCharCode(...bytes.subarray(i, i + 0x8000));
  return btoa(binario);
}
