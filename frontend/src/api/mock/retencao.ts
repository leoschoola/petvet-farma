/**
 * Painel do dono, retenção e fila de WhatsApp no modo demonstração. Mesmas rotas, regras, status e mensagens
 * da API (PainelService, RetencaoService, MensagemService). Sem servidor não há @Scheduled: o "robô" roda
 * quando alguém abre a retenção, e a mensagem sai da fila na leitura seguinte.
 */
import { paraReais } from '../../utils/venda';
import type { Especie, EstoqueItem, FormaPagamento, MargemExames, OrigemVenda, StatusMensagem, TipoMensagem } from '../tipos';
import { VACINAS } from '../tipos';
import { centavos, somar, type BalcaoDb, type FerramentasBalcao } from './balcao';
import { hojeIso, proximoId, texto, type EstoqueDb } from './catalogo';
import type { ClinicaDb } from './clinica';
import type { PedidosDb } from './pedidos';

export interface MensagemDb {
  id: number; clienteId: number; tipo: TipoMensagem; chave: string; texto: string; status: StatusMensagem; tentativas: number;
  motivo: string | null; criadoEm: string; enviadaEm: string | null;
}
export interface RetencaoDb { mensagens: MensagemDb[]; areas: Record<string, string> }

interface ClienteBase { id: number; nome: string; telefone: string; consentimentoWhatsapp: boolean; anonimizadoEm?: string }
interface PetBase { id: number; clienteId: number; nome: string; especie: Especie; ativo: boolean }
type Db = EstoqueDb & BalcaoDb & PedidosDb & ClinicaDb & RetencaoDb & { clientes: ClienteBase[]; pets: PetBase[] };

export interface FerramentasRetencao extends FerramentasBalcao {
  /** Chama outra rota do mock como o usuário logado: o painel reaproveita estoque, caixa, vacinas e exames. */
  consultar: <T>(url: string) => Promise<T | null>;
}

const CORTES = [30, 60, 90];
const FOLGA_DO_CORTE = 7;
const MINUTO = 60_000;
const VALIDADE: Record<TipoMensagem, number> = {
  PEDIDO: 2 * 60 * MINUTO, RESERVA: 48 * 60 * MINUTO, VACINA: 48 * 60 * MINUTO, SUMIDO: 48 * 60 * MINUTO,
};
const DIAS_DE_FALHA = 7;
const SAIR = ' Não quer mais receber? Desative em Minha conta ou avise na loja.';

/** Mesmos prefixos de CEP da migração V5 (~3 km da loja). */
export const semearRetencao = (): RetencaoDb => ({
  mensagens: [],
  areas: {
    '05810': 'Jardim São Luís', '05811': 'Jardim São Luís', '05812': 'Jardim São Luís', '05813': 'Jardim Ângela (divisa)',
    '05814': 'Jardim São João', '05815': 'Jardim São João', '05816': 'Jardim São João', '05817': 'Parque Santo Antônio',
    '05818': 'Parque Santo Antônio', '05819': 'Jardim Monte Azul',
  },
});

const diaDe = (iso: string) => new Date(iso).toLocaleDateString('sv-SE');
const somarDias = (iso: string, dias: number) => {
  const d = new Date(`${iso}T12:00:00`);
  d.setDate(d.getDate() + dias);
  return d.toLocaleDateString('sv-SE');
};
const diasEntre = (de: string, ate: string) => Math.round((Date.parse(`${ate}T12:00:00Z`) - Date.parse(`${de}T12:00:00Z`)) / 86_400_000);
const primeiroNome = (nome: string) => nome.trim().split(/\s+/)[0];

/** Movimento fictício dos últimos 40 dias, como o R__dados_demo_retencao.sql. */
export function semearMovimento(db: Db): void {
  // [produto, quantidade, custo de compra]. A coleira fica sem custo, de propósito.
  const itens: [number, number, number | null][] = [[1, 1, 142], [2, 3000, 15.5], [4, 4, 4.2], [9, 2, 14.3], [5, 1, 61], [8, 1, null]];
  const formas: FormaPagamento[] = ['PIX', 'DINHEIRO', 'DEBITO', 'CREDITO'];
  const sumidos: Record<number, number> = { 45: 3, 75: 4, 100: 5 };
  const lotes = new Map(itens.map(([produtoId]) => {
    const id = proximoId(db.lotes);
    db.lotes.push({ id, produtoId, codigo: 'DEMO-HIST', validade: produtoId === 5 ? somarDias(hojeIso(), 300) : null, quantidade: 0 });
    return [produtoId, id];
  }));
  for (let dia = 100; dia >= 1; dia--) {
    const data = somarDias(hojeIso(), -dia);
    if (dia > 40 && !(dia in sumidos)) continue;
    if (!(dia in sumidos) && new Date(`${data}T12:00:00`).getDay() === 0) continue;
    const as = (minutos: number) => new Date(new Date(`${data}T09:00:00`).getTime() + minutos * MINUTO).toISOString();
    const caixaId = proximoId(db.caixas);
    let dinheiro = 100;
    const n = dia > 40 ? 1 : 2 + ((dia * 7) % 4);
    for (let i = 1; i <= n; i++) {
      const [produtoId, quantidade, custo] = itens[(dia * 5 + i * 7) % 6];
      const produto = db.produtos.find((p) => p.id === produtoId)!;
      const total = paraReais(Math.round((centavos(produto.preco) * quantidade) / (produto.tipoVenda === 'GRANEL' ? 1000 : 1)));
      const formaPagamento = formas[(dia + i) % 4];
      const taxaPercentual = formaPagamento === 'DEBITO' ? 1.99 : formaPagamento === 'CREDITO' ? 3.49 : 0;
      const emDinheiro = formaPagamento === 'DINHEIRO';
      if (emDinheiro) dinheiro += total;
      const id = proximoId(db.vendas);
      db.vendas.push({ id, caixaId, clienteId: i === 1 ? sumidos[dia] ?? null : null, vendedorId: 2, criadoEm: as(i * 100), subtotal: total,
        desconto: 0, total, formaPagamento, parcelas: 1, valorRecebido: emDinheiro ? total : null, troco: emDinheiro ? 0 : null,
        taxaPercentual, taxaValor: paraReais(Math.round((centavos(total) * taxaPercentual) / 100)),
        itens: [{ produtoId, quantidade, precoUnitario: produto.preco, total, receitaConferida: false }] });
      const mov = { produtoId, loteId: lotes.get(produtoId)!, usuarioId: 1 };
      db.movimentacoes.push({ ...mov, id: proximoId(db.movimentacoes), tipo: 'ENTRADA', quantidade, custoUnitario: custo,
        motivo: 'compra (demo)', criadoEm: as(0) });
      db.movimentacoes.push({ ...mov, id: proximoId(db.movimentacoes), tipo: 'VENDA', quantidade: -quantidade, custoUnitario: null,
        motivo: `venda #${id}`, criadoEm: as(i * 100) });
    }
    const contado = paraReais(centavos(dinheiro));
    db.caixas.push({ id: caixaId, status: 'FECHADO', abertoPor: 2, abertoEm: as(0), valorAbertura: 100, fechadoPor: 2, fechadoEm: as(600),
      valorEsperado: contado, valorContado: contado, diferenca: 0, justificativa: null });
  }
}

// ---------- fila (outbox) ----------

const venceu = (m: MensagemDb) => Date.now() - Date.parse(m.criadoEm) > VALIDADE[m.tipo];
/** O aviso nunca chegou e já foi encerrado: pode voltar para a fila. */
const podeVoltar = (m: MensagemDb) => m.status === 'CANCELADA' || (m.status === 'FALHOU' && venceu(m));

/** Como o MensagemService.enfileirar: sem consentimento não entra, e a mesma chave entra uma vez só. */
export function enfileirar(db: Db, clienteId: number, tipo: TipoMensagem, chave: string, conteudo: string): MensagemDb | null {
  const cliente = db.clientes.find((c) => c.id === clienteId);
  const existente = db.mensagens.find((m) => m.chave === chave);
  if (!cliente?.consentimentoWhatsapp || (existente && !podeVoltar(existente))) return null;
  if (existente) {
    return Object.assign(existente, { texto: conteudo, status: 'PENDENTE', tentativas: 0, motivo: null, criadoEm: new Date().toISOString() });
  }
  const nova: MensagemDb = { id: proximoId(db.mensagens), clienteId, tipo, chave, texto: conteudo, status: 'PENDENTE', tentativas: 0,
    motivo: null, criadoEm: new Date().toISOString(), enviadaEm: null };
  db.mensagens.push(nova);
  return nova;
}

/** Aviso do pedido também vai para a fila do WhatsApp (NotificadorDePedidos). */
export function avisarPorWhatsapp(db: Db, pedidoId: number, conteudo: string): void {
  const p = db.pedidos.find((x) => x.id === pedidoId);
  if (!p) return;
  const prefixo = `pedido:${p.id}:`;
  db.mensagens.filter((m) => m.chave.startsWith(prefixo) && m.status === 'PENDENTE')
    .forEach((m) => Object.assign(m, { status: 'CANCELADA', motivo: 'um aviso mais novo tomou o lugar' }));
  enfileirar(db, p.clienteId, p.status === 'EXPIRADO' ? 'RESERVA' : 'PEDIDO', prefixo + p.status, `PetVet Farma: ${conteudo}`);
}

/** O envio fake: confere o consentimento de novo, e telefone terminado em 0000 simula número inválido. */
function enviarPendentes(db: Db): void {
  for (const m of db.mensagens.filter((x) => x.status === 'PENDENTE')) {
    const cliente = db.clientes.find((c) => c.id === m.clienteId)!;
    if (!cliente.consentimentoWhatsapp) Object.assign(m, { status: 'CANCELADA', motivo: 'o cliente não aceita mais mensagens' });
    else if (venceu(m)) Object.assign(m, { status: 'CANCELADA', motivo: 'passou da hora de avisar' });
    else if (cliente.telefone.endsWith('0000')) {
      Object.assign(m, { status: 'FALHOU', tentativas: m.tentativas + 1, motivo: 'o número não recebe WhatsApp' });
    } else Object.assign(m, { status: 'ENVIADA', tentativas: m.tentativas + 1, enviadaEm: new Date().toISOString() });
  }
}

// ---------- clientes sumidos ----------

interface Ausencia { cliente: ClienteBase; ultima: string; dias: number; corte: number; chave: string }

function ausencias(db: Db): Ausencia[] {
  const visitas = new Map<number, string>();
  const visitou = (clienteId: number | null | undefined, iso: string) => {
    if (clienteId && (visitas.get(clienteId) ?? '') < diaDe(iso)) visitas.set(clienteId, diaDe(iso));
  };
  db.vendas.forEach((v) => visitou(v.clienteId, v.criadoEm));
  db.pedidos.filter((p) => p.status !== 'CANCELADO' && p.status !== 'EXPIRADO')
    .forEach((p) => visitou(p.clienteId, p.eventos.find((e) => e.status === 'RETIRADO')?.em ?? p.criadoEm));
  db.atendimentos.forEach((a) => visitou(db.pets.find((p) => p.id === a.petId)?.clienteId, a.iniciadoEm));
  // Quem só tinha pets que se foram fica de fora.
  const vivo = (p: PetBase) => p.ativo && !db.atendimentos.some((a) => a.petId === p.id && a.tipo === 'EUTANASIA' && a.status === 'ASSINADO');
  return db.clientes.flatMap((cliente) => {
    const ultima = visitas.get(cliente.id);
    const pets = db.pets.filter((p) => p.clienteId === cliente.id);
    if (!ultima || cliente.anonimizadoEm || (pets.length > 0 && !pets.some(vivo))) return [];
    const dias = diasEntre(ultima, hojeIso());
    const corte = [...CORTES].reverse().find((c) => c <= dias) ?? 30;
    return [{ cliente, ultima, dias, corte, chave: `sumido:${cliente.id}:${ultima}:${corte}` }];
  }).sort((a, b) => b.ultima.localeCompare(a.ultima) || a.cliente.id - b.cliente.id);
}

function convite(a: Ausencia): string {
  const nome = primeiroNome(a.cliente.nome);
  const corpo = a.corte === 30
    ? `Oi, ${nome}! Faz um mês da sua última visita à PetVet Farma. A ração está acabando? Entregamos em casa ou deixamos separado para você.`
    : a.corte === 60
      ? `Oi, ${nome}! Sentimos sua falta na PetVet Farma. Como está seu pet? Se precisar de ração, remédio ou consulta, estamos aqui.`
      : `Oi, ${nome}! Faz um tempo que não nos vemos. Que tal conferir as vacinas e o vermífugo do seu pet? A PetVet Farma está de portas abertas.`;
  return corpo + SAIR;
}

async function rodarRobos(db: Db, f: FerramentasRetencao): Promise<void> {
  for (const a of ausencias(db).filter((x) => x.dias >= 30 && x.dias - x.corte < FOLGA_DO_CORTE)) {
    enfileirar(db, a.cliente.id, 'SUMIDO', a.chave, convite(a));
  }
  const proximas = await f.consultar<{ vacinaId: number; petId: number; pet: string; tipo: keyof typeof VACINAS; proximaDose: string; atrasada: boolean }[]>(
    '/vacinas/proximas?dias=7') ?? [];
  for (const v of proximas.filter((x) => !x.atrasada)) {
    const tutor = db.clientes.find((c) => c.id === db.pets.find((p) => p.id === v.petId)?.clienteId)!;
    enfileirar(db, tutor.id, 'VACINA', `vacina:${v.vacinaId}`,
      `Oi, ${primeiroNome(tutor.nome)}! A vacina ${VACINAS[v.tipo].nome} de ${v.pet} vence em ${v.proximaDose.slice(8, 10)}/${v.proximaDose.slice(5, 7)}. `
      + `Venha à PetVet Farma, de segunda a sábado, das 9h às 19h.${SAIR}`);
  }
}

// ---------- painel (as views "faturamento" e "faturamento_item" da migração V7) ----------

interface Faturado { origem: OrigemVenda; dia: string; total: number; taxa: number; itens: { produtoId: number; quantidade: number; total: number }[] }

function faturamento(db: Db): Faturado[] {
  return [
    ...db.vendas.map((v): Faturado => ({ origem: 'BALCAO', dia: diaDe(v.criadoEm), total: v.total, taxa: v.taxaValor,
      itens: v.itens.map((i) => ({ ...i, total: (i.total * v.total) / v.subtotal })) })),
    ...db.pedidos.filter((p) => p.tipo === 'ENTREGA' && p.status !== 'CANCELADO')
      .map((p): Faturado => ({ origem: 'ENTREGA', dia: diaDe(p.criadoEm), total: p.total, taxa: 0, itens: p.itens })),
    ...db.pedidos.filter((p) => p.status === 'RETIRADO').map((p): Faturado => ({ origem: 'RETIRADA',
      dia: diaDe(p.eventos.find((e) => e.status === 'RETIRADO')?.em ?? p.criadoEm), total: p.total, taxa: p.retiradaTaxaValor ?? 0, itens: p.itens })),
  ];
}

function produtosVendidos(db: Db, lista: Faturado[], ate: string) {
  const vendidos = new Map<number, { quantidade: number; total: number }>();
  lista.flatMap((x) => x.itens).forEach((i) => {
    const atual = vendidos.get(i.produtoId) ?? { quantidade: 0, total: 0 };
    vendidos.set(i.produtoId, { quantidade: atual.quantidade + i.quantidade, total: atual.total + i.total });
  });
  return [...vendidos].map(([produtoId, v]) => {
    const p = db.produtos.find((x) => x.id === produtoId)!;
    const entradas = db.movimentacoes.filter((m) => m.produtoId === produtoId && m.tipo === 'ENTRADA' && m.custoUnitario !== null && diaDe(m.criadoEm) <= ate);
    const comprado = entradas.reduce((s, m) => s + m.quantidade, 0);
    const medio = entradas.reduce((s, m) => s + m.quantidade * (m.custoUnitario ?? 0), 0) / comprado;
    const custo = comprado === 0 ? null : paraReais(centavos((medio * v.quantidade) / (p.tipoVenda === 'GRANEL' ? 1000 : 1)));
    const total = paraReais(centavos(v.total));
    return { produtoId, nome: p.nome, tipoVenda: p.tipoVenda, quantidade: v.quantidade, total, custo,
      margem: custo === null ? null : somar([total, -custo]) };
  }).sort((a, b) => b.total - a.total || a.nome.localeCompare(b.nome));
}

async function painel(db: Db, de: string, ate: string, f: FerramentasRetencao) {
  const tudo = faturamento(db);
  const entre = (x: Faturado, ini: string, fim: string) => x.dia >= ini && x.dia <= fim;
  const periodo = tudo.filter((x) => entre(x, de, ate));
  const dias = diasEntre(de, ate) + 1;
  const total = somar(periodo.map((x) => x.total));
  const taxas = somar(periodo.map((x) => x.taxa));
  const produtos = produtosVendidos(db, periodo, ate);
  const comCusto = produtos.filter((p) => p.custo !== null);
  const vendido = somar(comCusto.map((p) => p.total));
  const custo = somar(comCusto.map((p) => p.custo as number));
  const [exames, caixa, alertas, vacinas] = await Promise.all([
    f.consultar<MargemExames>(`/exames/margem?de=${de}&ate=${ate}`),
    f.consultar<{ dinheiroEsperado: number }>('/caixa/atual'),
    f.consultar<{ reposicao: EstoqueItem[] }>('/estoque/alertas?dias=0'),
    f.consultar<unknown[]>('/vacinas/proximas?dias=7'),
  ]);
  return {
    de, ate, vendas: periodo.length, faturamento: total, ticketMedio: periodo.length ? paraReais(Math.round(centavos(total) / periodo.length)) : 0,
    taxas, liquido: somar([total, -taxas]),
    faturamentoAnterior: somar(tudo.filter((x) => entre(x, somarDias(de, -dias), somarDias(de, -1))).map((x) => x.total)),
    porDia: Array.from({ length: dias }, (_, i) => {
      const dia = somarDias(de, i);
      return { dia, total: somar(periodo.filter((x) => x.dia === dia).map((x) => x.total)) };
    }),
    porOrigem: (['BALCAO', 'ENTREGA', 'RETIRADA'] as const).map((origem) => {
      const daOrigem = periodo.filter((x) => x.origem === origem);
      return { origem, quantidade: daOrigem.length, total: somar(daOrigem.map((x) => x.total)) };
    }).filter((x) => x.quantidade > 0).sort((a, b) => b.total - a.total),
    produtos: produtos.slice(0, 5),
    margemProdutos: { vendido, custo, margem: somar([vendido, -custo]), semCusto: produtos.length - comCusto.length },
    exames,
    agora: {
      caixaAberto: caixa !== null, dinheiroEsperado: caixa?.dinheiroEsperado ?? null,
      entregasEmAndamento: db.pedidos.filter((p) => ['RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA'].includes(p.status)).length,
      retiradasHoje: db.pedidos.filter((p) => p.status === 'RESERVADO' && p.dataRetirada === hojeIso()).length,
      reposicao: alertas?.reposicao ?? [], vacinasVencendo: vacinas?.length ?? 0,
      clientesSumidos: ausencias(db).filter((a) => a.dias >= 30).length,
      mensagensComFalha: db.mensagens.filter((m) => m.status === 'FALHOU' && diaDe(m.criadoEm) >= somarDias(hojeIso(), -DIAS_DE_FALHA)).length,
    },
  };
}

// ---------- rotas ----------

export async function rotearRetencao(db: Db, metodo: string, caminho: string, busca: URLSearchParams,
  corpo: Record<string, unknown>, f: FerramentasRetencao): Promise<Response | null> {
  let m: RegExpMatchArray | null;
  const mensagemDto = (x: MensagemDb) => ({ id: x.id, clienteId: x.clienteId, cliente: f.nomeCliente(x.clienteId) ?? '', tipo: x.tipo,
    texto: x.texto, status: x.status, tentativas: x.tentativas, motivo: x.motivo, criadoEm: x.criadoEm, enviadaEm: x.enviadaEm,
    podeReenviar: x.status === 'FALHOU' && !venceu(x) });

  if (caminho === '/painel' && metodo === 'GET') {
    const de = busca.get('de') ?? '';
    const ate = busca.get('ate') ?? '';
    f.exigirLogin();
    if (!de || !ate) throw f.erro(400, `parâmetro obrigatório ausente: ${de ? 'ate' : 'de'}`);
    f.exigirPerfil('DONO');
    if (ate < de) throw f.erro(422, 'a data final vem antes da inicial');
    if (ate > `${Number(de.slice(0, 4)) + 1}${de.slice(4)}`) throw f.erro(422, 'escolha um período de até 1 ano');
    return f.json(200, await painel(db, de, ate, f));
  }

  if (caminho === '/retencao/sumidos' && metodo === 'GET') {
    f.exigirPerfil('DONO');
    const dias = Number(busca.get('dias') ?? 30);
    if (!CORTES.includes(dias)) throw f.erro(422, 'escolha 30, 60 ou 90 dias');
    return f.json(200, ausencias(db).filter((a) => a.dias >= dias).map((a) => ({
      clienteId: a.cliente.id, cliente: a.cliente.nome, telefone: a.cliente.telefone, ultimaVisita: a.ultima, dias: a.dias,
      aceitaWhatsapp: a.cliente.consentimentoWhatsapp, avisado: db.mensagens.some((x) => x.chave === a.chave && !podeVoltar(x)), mensagem: convite(a),
    })));
  }
  if ((m = caminho.match(/^\/retencao\/sumidos\/(\d+)\/mensagem$/)) && metodo === 'POST') {
    f.exigirPerfil('DONO');
    const id = Number(m[1]);
    const cliente = db.clientes.find((c) => c.id === id);
    if (!cliente) throw f.erro(404, 'cliente não encontrado');
    const a = ausencias(db).find((x) => x.cliente.id === id && x.dias >= 30);
    if (!a) throw f.erro(422, 'este cliente não está sumido');
    if (!cliente.consentimentoWhatsapp) throw f.erro(422, 'o cliente não aceitou receber mensagens pelo WhatsApp');
    const nova = enfileirar(db, id, 'SUMIDO', a.chave, convite(a));
    if (!nova) throw f.erro(409, 'este cliente já recebeu o convite desta fase');
    f.salvar();
    return f.json(201, mensagemDto(nova));
  }
  if (caminho === '/retencao/mensagens' && metodo === 'GET') {
    f.exigirPerfil('DONO');
    const status = busca.get('status');
    // Responde como a fila está agora e, depois, o "robô" trabalha: na próxima leitura a mensagem já saiu.
    const lista = db.mensagens.filter((x) => !status || x.status === status)
      .sort((a, b) => b.criadoEm.localeCompare(a.criadoEm) || b.id - a.id).slice(0, 50).map(mensagemDto);
    enviarPendentes(db);
    await rodarRobos(db, f);
    f.salvar();
    return f.json(200, lista);
  }
  if ((m = caminho.match(/^\/retencao\/mensagens\/(\d+)\/reenviar$/)) && metodo === 'POST') {
    f.exigirPerfil('DONO');
    const alvo = db.mensagens.find((x) => x.id === Number(m![1]));
    if (!alvo) throw f.erro(404, 'mensagem não encontrada');
    if (alvo.status !== 'FALHOU') throw f.erro(422, 'só dá para reenviar mensagem que falhou');
    if (venceu(alvo)) throw f.erro(422, 'esta mensagem já passou da hora de avisar');
    Object.assign(alvo, { status: 'PENDENTE', tentativas: 0, motivo: null });
    f.salvar();
    return f.json(200, mensagemDto(alvo));
  }

  if (caminho === '/entrega/area' && metodo === 'GET') {
    f.exigirPerfil('DONO');
    return f.json(200, Object.entries(db.areas).sort(([a], [b]) => a.localeCompare(b)).map(([cepPrefixo, regiao]) => ({ cepPrefixo, regiao })));
  }
  if ((m = caminho.match(/^\/entrega\/area\/([^/]+)$/))) {
    const prefixo = decodeURIComponent(m[1]);
    if (metodo === 'PUT') {
      f.exigirLogin();
      const regiao = texto(corpo.regiao);
      f.validar([['regiao', !regiao, 'informe a região'], ['regiao', regiao.length > 80, 'tamanho deve ser entre 0 e 80']]);
      f.exigirPerfil('DONO');
      if (!/^\d{5}$/.test(prefixo)) throw f.erro(422, 'informe os 5 primeiros números do CEP');
      db.areas[prefixo] = regiao;
      f.salvar();
      return f.json(200, { cepPrefixo: prefixo, regiao });
    }
    if (metodo === 'DELETE') {
      f.exigirPerfil('DONO');
      if (!(prefixo in db.areas)) throw f.erro(404, 'área de entrega não encontrada');
      delete db.areas[prefixo];
      f.salvar();
      return f.json(204);
    }
  }
  return null;
}
