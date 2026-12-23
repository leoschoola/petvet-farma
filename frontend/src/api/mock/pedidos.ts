/**
 * Loja online no modo demonstração. Mesmas rotas, regras, ordem de checagem, status e mensagens do
 * PedidoService da API. O job que expira reservas aqui roda "preguiçoso": a cada chamada de pedidos.
 */
import { calcularPedido, DIAS_MAX_RETIRADA, FRETE_CENTAVOS } from '../../utils/pedido';
import { calcularVenda, ErroCalculo, paraReais, totalDoItemCentavos } from '../../utils/venda';
import type { Endereco, FormaPagamento, MetodoPagamentoOnline, StatusPedido, TipoPedido } from '../tipos';
import {
  caixaDoDia, centavos, duasCasas, ehNumero, FORMAS, lotesVendaveis, OPERA, somar,
  type BalcaoDb, type FerramentasBalcao,
} from './balcao';
import { hojeIso, proximoId, type EstoqueDb, type MovimentacaoDb } from './catalogo';

interface ItemPedidoDb { produtoId: number; quantidade: number; precoUnitario: number; total: number }
export interface PedidoDb {
  id: number; clienteId: number; tipo: TipoPedido; status: StatusPedido; subtotal: number; frete: number; total: number;
  sinal: number | null; creditoUsado: number; pagoOnline: number; metodoOnline: MetodoPagamentoOnline | null;
  cobrancaId: string | null; dataRetirada: string | null; enderecoEntrega: string | null; itens: ItemPedidoDb[];
  eventos: { status: StatusPedido; em: string }[]; criadoEm: string;
  retiradaCaixaId: number | null; retiradaForma: FormaPagamento | null; retiradaParcelas: number | null;
  retiradaValor: number | null; retiradaRecebido: number | null; retiradaTroco: number | null;
  retiradaTaxaPercentual: number | null; retiradaTaxaValor: number | null;
}
interface CreditoDb { id: number; clienteId: number; valor: number; motivo: string; pedidoId: number | null; criadoEm: string }
interface NotificacaoDb { id: number; usuarioId: number; texto: string; pedidoId: number | null; lida: boolean; criadoEm: string }
export interface PedidosDb { pedidos: PedidoDb[]; creditos: CreditoDb[]; notificacoes: NotificacaoDb[] }

interface ClienteDoPedido { id: number; usuarioId: number | null; nome: string; endereco: Endereco }
type Db = EstoqueDb & BalcaoDb & PedidosDb & { clientes: ClienteDoPedido[] };

export const semearPedidos = (): PedidosDb => ({ pedidos: [], creditos: [], notificacoes: [] });

/** Mesmos prefixos de CEP da migração V5 (~3 km da loja). */
const AREA: Record<string, string> = {
  '05810': 'Jardim São Luís', '05811': 'Jardim São Luís', '05812': 'Jardim São Luís', '05813': 'Jardim Ângela (divisa)',
  '05814': 'Jardim São João', '05815': 'Jardim São João', '05816': 'Jardim São João', '05817': 'Parque Santo Antônio',
  '05818': 'Parque Santo Antônio', '05819': 'Jardim Monte Azul',
};
const FRETE = paraReais(FRETE_CENTAVOS);
const DESCRICAO: Record<StatusPedido, string> = {
  RECEBIDO: 'pedido recebido', SEPARANDO: 'separando os produtos', SAIU_PARA_ENTREGA: 'saiu para entrega',
  ENTREGUE: 'entregue', RESERVADO: 'reservado para retirada', RETIRADO: 'retirado na loja', EXPIRADO: 'reserva expirada',
  CANCELADO: 'cancelado',
};
const PROXIMOS: Partial<Record<StatusPedido, StatusPedido[]>> = {
  RECEBIDO: ['SEPARANDO', 'CANCELADO'], SEPARANDO: ['SAIU_PARA_ENTREGA'], SAIU_PARA_ENTREGA: ['ENTREGUE'],
  RESERVADO: ['RETIRADO', 'EXPIRADO', 'CANCELADO'],
};
const PROXIMO_DA_ENTREGA: Partial<Record<StatusPedido, StatusPedido>> = {
  RECEBIDO: 'SEPARANDO', SEPARANDO: 'SAIU_PARA_ENTREGA', SAIU_PARA_ENTREGA: 'ENTREGUE',
};
const ATIVOS: StatusPedido[] = ['RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA', 'RESERVADO'];
const METODOS: MetodoPagamentoOnline[] = ['PIX', 'CARTAO'];

const podeIrPara = (de: StatusPedido, para: StatusPedido) => (PROXIMOS[de] ?? []).includes(para);
const formatarCep = (d: string) => (d.length === 8 ? `${d.slice(0, 5)}-${d.slice(5)}` : d);
const diaMes = (iso: string) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;
const somarDias = (iso: string, dias: number) => {
  const d = new Date(`${iso}T12:00:00`);
  d.setDate(d.getDate() + dias);
  return d.toLocaleDateString('sv-SE');
};
const qtdLegivel = (q: number, tipo: string) => (tipo === 'GRANEL' ? `${q} g` : `${q} un.`);

function saldoCredito(db: Db, clienteId: number): number {
  return somar(db.creditos.filter((c) => c.clienteId === clienteId).map((c) => c.valor));
}

function avisar(db: Db, usuarioId: number | null, texto: string, pedidoId: number) {
  if (usuarioId === null) return;
  db.notificacoes.push({ id: proximoId(db.notificacoes), usuarioId, texto, pedidoId, lida: false, criadoEm: new Date().toISOString() });
}

function mudarStatus(p: PedidoDb, novo: StatusPedido, f: FerramentasBalcao) {
  if (!podeIrPara(p.status, novo)) {
    throw f.erro(422, `o pedido está ${DESCRICAO[p.status]} e não pode ir para ${DESCRICAO[novo]}`);
  }
  p.status = novo;
  p.eventos.push({ status: novo, em: new Date().toISOString() });
}

function pedidoDto(db: Db, p: PedidoDb, f: FerramentasBalcao) {
  const equipe = f.quem?.perfil === 'DONO' || f.quem?.perfil === 'FUNCIONARIO';
  const cliente = db.clientes.find((c) => c.id === p.clienteId);
  return {
    id: p.id, tipo: p.tipo, status: p.status, statusDescricao: DESCRICAO[p.status], cliente: cliente?.nome ?? '',
    itens: p.itens.map((i) => {
      const prod = db.produtos.find((x) => x.id === i.produtoId);
      return { ...i, nome: prod?.nome ?? '', tipoVenda: prod?.tipoVenda ?? 'UNIDADE' };
    }),
    subtotal: p.subtotal, frete: p.frete, total: p.total, sinal: p.sinal,
    restante: p.sinal === null ? null : paraReais(centavos(p.total) - centavos(p.sinal)),
    creditoUsado: p.creditoUsado, pagoOnline: p.pagoOnline, metodoOnline: p.metodoOnline, dataRetirada: p.dataRetirada,
    enderecoEntrega: p.enderecoEntrega,
    eventos: p.eventos.map((e) => ({ status: e.status, descricao: DESCRICAO[e.status], em: e.em })),
    proximoStatus: equipe ? PROXIMO_DA_ENTREGA[p.status] ?? null : null,
    podeCancelar: podeIrPara(p.status, 'CANCELADO'),
    retiradaForma: p.retiradaForma, retiradaValor: p.retiradaValor, retiradaTroco: p.retiradaTroco,
    retiradaTaxaValor: f.quem?.perfil === 'DONO' ? p.retiradaTaxaValor : null, criadoEm: p.criadoEm,
  };
}

function resumoDto(db: Db, p: PedidoDb) {
  return {
    id: p.id, tipo: p.tipo, status: p.status, statusDescricao: DESCRICAO[p.status],
    cliente: db.clientes.find((c) => c.id === p.clienteId)?.nome ?? '', total: p.total,
    restante: p.sinal === null ? null : paraReais(centavos(p.total) - centavos(p.sinal)), dataRetirada: p.dataRetirada,
    criadoEm: p.criadoEm,
  };
}

/** Cancelar ou expirar: estoque volta aos mesmos lotes, dinheiro volta (estorno ou crédito). */
function encerrarDevolvendo(db: Db, p: PedidoDb, novo: StatusPedido, usuarioId: number, f: FerramentasBalcao) {
  mudarStatus(p, novo, f);
  const agora = new Date().toISOString();
  const saidas = db.movimentacoes.filter((m) => m.pedidoId === p.id && m.tipo === 'PEDIDO');
  for (const s of saidas) {
    const lote = db.lotes.find((l) => l.id === s.loteId);
    if (lote) lote.quantidade += -s.quantidade;
    db.movimentacoes.push({ id: proximoId(db.movimentacoes), produtoId: s.produtoId, loteId: s.loteId, tipo: 'DEVOLUCAO_PEDIDO',
      quantidade: -s.quantidade, custoUnitario: null, motivo: `devolução do pedido #${p.id}`, usuarioId, criadoEm: agora, pedidoId: p.id });
  }
  const cliente = db.clientes.find((c) => c.id === p.clienteId)!;
  let aviso: string;
  if (p.tipo === 'ENTREGA') {
    if (p.creditoUsado > 0) {
      db.creditos.push({ id: proximoId(db.creditos), clienteId: p.clienteId, valor: p.creditoUsado,
        motivo: `crédito devolvido do pedido #${p.id}`, pedidoId: p.id, criadoEm: agora });
    }
    aviso = `Pedido #${p.id} cancelado. O valor pago volta pelo mesmo meio de pagamento.`;
  } else {
    db.creditos.push({ id: proximoId(db.creditos), clienteId: p.clienteId, valor: p.sinal ?? 0,
      motivo: `sinal da reserva #${p.id}${novo === 'EXPIRADO' ? ' (expirada)' : ' (cancelada)'}`, pedidoId: p.id, criadoEm: agora });
    aviso = `Reserva #${p.id}${novo === 'EXPIRADO' ? ' expirou' : ' cancelada'}. O sinal de R$ ${(p.sinal ?? 0).toFixed(2).replace('.', ',')} virou crédito para a próxima compra.`;
  }
  avisar(db, cliente.usuarioId, aviso, p.id);
}

/** O "job" das 00:05, rodado a cada chamada: reserva que passou do dia expira. */
function expirarVencidas(db: Db, f: FerramentasBalcao) {
  const hoje = hojeIso();
  for (const p of db.pedidos.filter((x) => x.status === 'RESERVADO' && x.dataRetirada !== null && x.dataRetirada < hoje)) {
    const usuario = db.clientes.find((c) => c.id === p.clienteId)?.usuarioId ?? 1;
    encerrarDevolvendo(db, p, 'EXPIRADO', usuario, f);
  }
}

function exigirPosseOuEquipe(db: Db, p: PedidoDb, f: FerramentasBalcao) {
  const quem = f.quem!;
  if (quem.perfil === 'DONO' || quem.perfil === 'FUNCIONARIO') return;
  const dono = db.clientes.find((c) => c.id === p.clienteId)?.usuarioId;
  if (quem.perfil !== 'CLIENTE' || dono !== quem.id) throw f.erro(403, 'este pedido não é seu');
}

function clienteDoLogado(db: Db, f: FerramentasBalcao): ClienteDoPedido {
  const c = db.clientes.find((x) => x.usuarioId === f.quem?.id);
  if (!c) throw f.erro(422, 'complete seu cadastro antes de comprar');
  return c;
}

export async function rotearPedidos(db: Db, metodo: string, caminho: string, busca: URLSearchParams,
  corpo: Record<string, unknown>, f: FerramentasBalcao): Promise<Response | null> {
  let m: RegExpMatchArray | null;

  if ((m = caminho.match(/^\/entrega\/cep\/([^/]+)$/)) && metodo === 'GET') {
    const digitos = decodeURIComponent(m[1]).replace(/\D/g, '');
    if (digitos.length !== 8) throw f.erro(422, 'CEP precisa ter 8 dígitos');
    const regiao = AREA[digitos.slice(0, 5)] ?? null;
    return f.json(200, { cep: formatarCep(digitos), atende: regiao !== null, regiao, frete: regiao ? FRETE : null });
  }

  if (caminho === '/notificacoes' && metodo === 'GET') {
    const quem = f.exigirLogin();
    const minhas = db.notificacoes.filter((n) => n.usuarioId === quem.id).sort((a, b) => b.id - a.id);
    return f.json(200, { naoLidas: minhas.filter((n) => !n.lida).length,
      avisos: minhas.slice(0, 30).map((n) => ({ id: n.id, texto: n.texto, pedidoId: n.pedidoId, lida: n.lida, em: n.criadoEm })) });
  }
  if (caminho === '/notificacoes/lidas' && metodo === 'POST') {
    const quem = f.exigirLogin();
    db.notificacoes.filter((n) => n.usuarioId === quem.id).forEach((n) => { n.lida = true; });
    f.salvar();
    return f.json(204);
  }

  if (!caminho.startsWith('/pedidos')) return null;
  expirarVencidas(db, f);

  if (caminho === '/pedidos' && metodo === 'POST') {
    f.exigirLogin();
    const itens = Array.isArray(corpo.itens) ? (corpo.itens as Record<string, unknown>[]) : [];
    const pagamento = (corpo.pagamento ?? null) as Record<string, unknown> | null;
    f.validar([
      ['tipo', corpo.tipo !== 'ENTREGA' && corpo.tipo !== 'RETIRADA', 'escolha entrega ou retirada na loja'],
      ['itens', itens.length === 0, 'o carrinho está vazio'],
      ['itens', itens.length > 50, 'no máximo 50 itens por pedido'],
      ['pagamento.metodo', pagamento !== null && !METODOS.includes(pagamento.metodo as MetodoPagamentoOnline), 'escolha Pix ou cartão'],
      ...itens.flatMap((it, i): [string, boolean, string][] => [
        [`itens[${i}].produtoId`, it.produtoId == null, 'informe o produto'],
        [`itens[${i}].quantidade`, it.quantidade == null, 'informe a quantidade'],
        [`itens[${i}].quantidade`, ehNumero(it.quantidade) && it.quantidade <= 0, 'a quantidade precisa ser maior que zero'],
        [`itens[${i}].quantidade`, ehNumero(it.quantidade) && it.quantidade > 100_000, 'quantidade grande demais para a loja online'],
      ]),
    ]);
    const quem = f.exigirPerfil('CLIENTE');
    const tipo = corpo.tipo as TipoPedido;
    const hoje = hojeIso();

    const ids = new Set<number>();
    for (const it of itens) {
      if (ids.has(it.produtoId as number)) throw f.erro(422, 'o mesmo produto aparece duas vezes: junte as quantidades');
      ids.add(it.produtoId as number);
    }
    const dataRetirada = typeof corpo.dataRetirada === 'string' ? corpo.dataRetirada : null;
    if (tipo === 'RETIRADA') {
      if (!dataRetirada) throw f.erro(422, 'escolha o dia da retirada');
      const limite = somarDias(hoje, DIAS_MAX_RETIRADA);
      if (dataRetirada < hoje || dataRetirada > limite) throw f.erro(422, `a retirada vai de hoje até ${diaMes(limite)}`);
      if (new Date(`${dataRetirada}T12:00:00`).getDay() === 0) throw f.erro(422, 'a loja não abre aos domingos: escolha outro dia');
    }

    const cliente = db.clientes.find((c) => c.usuarioId === quem.id);
    if (!cliente) throw f.erro(422, 'complete seu cadastro antes de comprar');
    let endereco: string | null = null;
    if (tipo === 'ENTREGA') {
      const e = cliente.endereco;
      if (!AREA[e.cep.slice(0, 5)]) {
        throw f.erro(422, `entregamos só até 3 km da loja: o CEP ${formatarCep(e.cep)} fica fora da área. Escolha retirar na loja`);
      }
      endereco = `${e.logradouro}, ${e.numero}${e.complemento ? ` - ${e.complemento}` : ''} - ${e.bairro}, ${e.cidade}/${e.uf} - CEP ${formatarCep(e.cep)}`;
    }
    const produtos = itens.map((it) => db.produtos.find((p) => p.id === it.produtoId));
    if (produtos.some((p) => !p)) throw f.erro(422, 'produto não encontrado');

    const validoAte = tipo === 'RETIRADA' ? dataRetirada! : hoje;
    const totais: number[] = [];
    itens.forEach((it, i) => {
      const p = produtos[i]!;
      const qtd = it.quantidade as number;
      if (!p.ativo) throw f.erro(422, `o produto ${p.nome} não está mais à venda`);
      if (p.exigeReceita) throw f.erro(422, `o produto ${p.nome} exige receita: compre no balcão, com a receita em mãos`);
      const total = totalDoItemCentavos(p.preco, qtd, p.tipoVenda);
      if (total <= 0) throw f.erro(422, `quantidade pequena demais de ${p.nome}`);
      const disponivel = lotesVendaveis(db, p.id, validoAte).reduce((s, l) => s + l.quantidade, 0);
      if (disponivel < qtd) throw f.erro(422, `estoque insuficiente de ${p.nome}: há ${qtdLegivel(disponivel, p.tipoVenda)}`);
      totais.push(total);
    });

    const { subtotal, frete, total, devidoAgora: devido, creditoUsado: credito, pagarOnline: online } =
      calcularPedido(totais, tipo, centavos(saldoCredito(db, cliente.id)), corpo.usarCredito === true);
    if (devido <= 0) throw f.erro(422, 'valor pequeno demais para reservar: aumente a quantidade');
    let metodo: MetodoPagamentoOnline | null = null;
    if (online > 0) {
      if (!pagamento) throw f.erro(422, 'escolha como pagar: Pix ou cartão');
      metodo = pagamento.metodo as MetodoPagamentoOnline;
      if (pagamento.simularRecusa === true) throw f.erro(422, 'pagamento recusado pela operadora (simulação)');
    }

    const agora = new Date().toISOString();
    const pedido: PedidoDb = {
      id: proximoId(db.pedidos), clienteId: cliente.id, tipo, status: tipo === 'ENTREGA' ? 'RECEBIDO' : 'RESERVADO',
      subtotal: paraReais(subtotal), frete: paraReais(frete), total: paraReais(total),
      sinal: tipo === 'RETIRADA' ? paraReais(devido) : null, creditoUsado: paraReais(credito), pagoOnline: paraReais(online),
      metodoOnline: online > 0 ? metodo : null, cobrancaId: online > 0 ? `FAKE-${crypto.randomUUID()}` : null,
      dataRetirada: tipo === 'RETIRADA' ? dataRetirada : null, enderecoEntrega: endereco,
      itens: itens.map((it, i) => ({ produtoId: it.produtoId as number, quantidade: it.quantidade as number,
        precoUnitario: produtos[i]!.preco, total: paraReais(totais[i]) })),
      eventos: [{ status: tipo === 'ENTREGA' ? 'RECEBIDO' : 'RESERVADO', em: agora }], criadoEm: agora,
      retiradaCaixaId: null, retiradaForma: null, retiradaParcelas: null, retiradaValor: null, retiradaRecebido: null,
      retiradaTroco: null, retiradaTaxaPercentual: null, retiradaTaxaValor: null,
    };
    db.pedidos.push(pedido);
    if (credito > 0) {
      db.creditos.push({ id: proximoId(db.creditos), clienteId: cliente.id, valor: -paraReais(credito),
        motivo: `usado no pedido #${pedido.id}`, pedidoId: pedido.id, criadoEm: agora });
    }
    itens.forEach((it) => {
      let falta = it.quantidade as number;
      for (const lote of lotesVendaveis(db, it.produtoId as number, validoAte)) {
        if (falta === 0) break;
        const tirar = Math.min(falta, lote.quantidade);
        lote.quantidade -= tirar;
        const mov: MovimentacaoDb = { id: proximoId(db.movimentacoes), produtoId: lote.produtoId, loteId: lote.id, tipo: 'PEDIDO',
          quantidade: -tirar, custoUnitario: null, motivo: `pedido #${pedido.id}`, usuarioId: quem.id, criadoEm: agora, pedidoId: pedido.id };
        db.movimentacoes.push(mov);
        falta -= tirar;
      }
    });
    avisar(db, quem.id, tipo === 'ENTREGA'
      ? `Recebemos seu pedido #${pedido.id}. Avisamos quando sair para entrega.`
      : `Reserva #${pedido.id} confirmada. Retire até ${diaMes(dataRetirada!)} e pague o restante na loja.`, pedido.id);
    f.salvar();
    return f.json(201, pedidoDto(db, pedido, f));
  }

  if (caminho === '/pedidos/meus' && metodo === 'GET') {
    f.exigirPerfil('CLIENTE');
    const c = clienteDoLogado(db, f);
    return f.json(200, db.pedidos.filter((p) => p.clienteId === c.id).sort((a, b) => b.id - a.id).map((p) => resumoDto(db, p)));
  }
  if (caminho === '/pedidos/credito' && metodo === 'GET') {
    f.exigirPerfil('CLIENTE');
    const c = clienteDoLogado(db, f);
    return f.json(200, { saldo: saldoCredito(db, c.id), extrato: db.creditos.filter((x) => x.clienteId === c.id)
      .sort((a, b) => b.id - a.id).map((x) => ({ valor: x.valor, motivo: x.motivo, pedidoId: x.pedidoId, em: x.criadoEm })) });
  }
  if (caminho === '/pedidos/comprar-de-novo' && metodo === 'GET') {
    f.exigirPerfil('CLIENTE');
    const c = clienteDoLogado(db, f);
    const compras = new Map<number, { ultima: string; vezes: number }>();
    const somarCompra = (produtoId: number, em: string) => {
      const atual = compras.get(produtoId);
      compras.set(produtoId, { ultima: !atual || em > atual.ultima ? em : atual.ultima, vezes: (atual?.vezes ?? 0) + 1 });
    };
    db.pedidos.filter((p) => p.clienteId === c.id && p.status !== 'CANCELADO' && p.status !== 'EXPIRADO')
      .forEach((p) => p.itens.forEach((i) => somarCompra(i.produtoId, p.criadoEm)));
    db.vendas.filter((v) => v.clienteId === c.id).forEach((v) => v.itens.forEach((i) => somarCompra(i.produtoId, v.criadoEm)));
    const hoje = hojeIso();
    const lista = [...compras.entries()]
      .map(([id, info]) => ({ p: db.produtos.find((x) => x.id === id), info }))
      .filter((x) => x.p?.ativo)
      .map(({ p, info }) => ({
        produto: { id: p!.id, nome: p!.nome, descricao: p!.descricao, categoria: null, codigoBarras: p!.codigoBarras,
          especie: p!.especie, tipoVenda: p!.tipoVenda, preco: p!.preco, exigeReceita: p!.exigeReceita,
          controlaValidade: p!.controlaValidade, estoqueMinimo: null, ativo: true, temImagem: false,
          disponivel: db.lotes.some((l) => l.produtoId === p!.id && l.quantidade > 0 && (!l.validade || l.validade >= hoje)) },
        ultimaCompra: new Date(info.ultima).toLocaleDateString('sv-SE'), vezes: info.vezes,
      }))
      .sort((a, b) => b.ultimaCompra.localeCompare(a.ultimaCompra) || a.produto.nome.localeCompare(b.produto.nome))
      .slice(0, 8);
    return f.json(200, lista);
  }
  if (caminho === '/pedidos' && metodo === 'GET') {
    f.exigirPerfil(...OPERA);
    const ativos = busca.get('ativos') !== 'false';
    const lista = ativos ? db.pedidos.filter((p) => ATIVOS.includes(p.status)).sort((a, b) => a.id - b.id)
      : [...db.pedidos].sort((a, b) => b.id - a.id).slice(0, 100);
    return f.json(200, lista.map((p) => resumoDto(db, p)));
  }

  if ((m = caminho.match(/^\/pedidos\/(\d+)(\/(cancelar|avancar|retirada))?$/))) {
    const acao = m[3];
    if (!acao && metodo === 'GET') {
      f.exigirPerfil('CLIENTE', ...OPERA);
      const p = db.pedidos.find((x) => x.id === Number(m![1]));
      if (!p) throw f.erro(404, 'pedido não encontrado');
      exigirPosseOuEquipe(db, p, f);
      return f.json(200, pedidoDto(db, p, f));
    }
    if (acao === 'cancelar' && metodo === 'POST') {
      const quem = f.exigirPerfil('CLIENTE', ...OPERA);
      const p = db.pedidos.find((x) => x.id === Number(m![1]));
      if (!p) throw f.erro(404, 'pedido não encontrado');
      exigirPosseOuEquipe(db, p, f);
      encerrarDevolvendo(db, p, 'CANCELADO', quem.id, f);
      f.salvar();
      return f.json(200, pedidoDto(db, p, f));
    }
    if (acao === 'avancar' && metodo === 'POST') {
      f.exigirPerfil(...OPERA);
      const p = db.pedidos.find((x) => x.id === Number(m![1]));
      if (!p) throw f.erro(404, 'pedido não encontrado');
      const proximo = PROXIMO_DA_ENTREGA[p.status];
      if (!proximo) {
        throw f.erro(422, p.tipo === 'RETIRADA' ? 'reserva não avança por aqui: registre a retirada no balcão'
          : `o pedido já está ${DESCRICAO[p.status]}`);
      }
      mudarStatus(p, proximo, f);
      const usuario = db.clientes.find((c) => c.id === p.clienteId)?.usuarioId ?? null;
      avisar(db, usuario, proximo === 'SEPARANDO' ? `Pedido #${p.id}: estamos separando seus produtos.`
        : proximo === 'SAIU_PARA_ENTREGA' ? `Pedido #${p.id} saiu para entrega.` : `Pedido #${p.id} entregue. Obrigado!`, p.id);
      f.salvar();
      return f.json(200, pedidoDto(db, p, f));
    }
    if (acao === 'retirada' && metodo === 'POST') {
      f.exigirLogin();
      f.validar([
        ['formaPagamento', !FORMAS.includes(corpo.formaPagamento as FormaPagamento), 'informe a forma de pagamento'],
        ['parcelas', corpo.parcelas != null && (!ehNumero(corpo.parcelas) || corpo.parcelas < 1 || corpo.parcelas > 12), 'parcelas vão de 1 a 12'],
        ['valorRecebido', ehNumero(corpo.valorRecebido) && !duasCasas(corpo.valorRecebido), 'valor com no máximo 2 casas decimais'],
      ]);
      f.exigirPerfil(...OPERA);
      const caixa = caixaDoDia(db, f);
      const p = db.pedidos.find((x) => x.id === Number(m![1]));
      if (!p) throw f.erro(404, 'pedido não encontrado');
      if (p.tipo !== 'RETIRADA') throw f.erro(422, 'este pedido é de entrega, não de retirada');
      const forma = corpo.formaPagamento as FormaPagamento;
      const parcelas = (corpo.parcelas as number | null | undefined) ?? 1;
      if (forma !== 'CREDITO' && parcelas !== 1) throw f.erro(422, 'parcelas só no crédito');
      const taxa = forma === 'DEBITO' || forma === 'CREDITO'
        ? db.taxas.find((t) => t.forma === forma && t.parcelas === parcelas)?.percentual ?? 0 : 0;
      const restante = centavos(p.total) - centavos(p.sinal ?? 0);
      let r;
      try {
        r = calcularVenda([restante], null, null, forma, ehNumero(corpo.valorRecebido) ? corpo.valorRecebido : null, taxa);
      } catch (e) {
        if (e instanceof ErroCalculo) throw f.erro(422, e.message);
        throw e;
      }
      mudarStatus(p, 'RETIRADO', f);
      Object.assign(p, { retiradaCaixaId: caixa.id, retiradaForma: forma, retiradaParcelas: parcelas,
        retiradaValor: paraReais(r.total), retiradaRecebido: r.valorRecebido === null ? null : paraReais(r.valorRecebido),
        retiradaTroco: r.troco === null ? null : paraReais(r.troco), retiradaTaxaPercentual: taxa, retiradaTaxaValor: paraReais(r.taxa) });
      const usuario = db.clientes.find((c) => c.id === p.clienteId)?.usuarioId ?? null;
      avisar(db, usuario, `Reserva #${p.id} retirada. Obrigado pela visita!`, p.id);
      f.salvar();
      return f.json(200, pedidoDto(db, p, f));
    }
  }
  return null;
}

