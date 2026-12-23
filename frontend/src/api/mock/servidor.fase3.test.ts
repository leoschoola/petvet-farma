import { reiniciarMock, responderMock } from './servidor';
import { SENHA_DEMO } from './dados';

const comToken = (token?: string): Record<string, string> => (token ? { Authorization: `Bearer ${token}` } : {});
const post = (corpo: unknown, token?: string, metodo = 'POST'): RequestInit => ({
  method: metodo,
  headers: { 'Content-Type': 'application/json', ...comToken(token) },
  body: JSON.stringify(corpo),
});
const get = (token?: string): RequestInit => ({ headers: comToken(token) });

async function login(email: string): Promise<string> {
  const resposta = await responderMock('/auth/login', post({ email, senha: SENHA_DEMO }));
  return (await resposta.json()).token;
}

const venda = (extra: Record<string, unknown>) => ({
  itens: [{ produtoId: 4, quantidade: 2, receitaConferida: false }], clienteId: null, descontoTipo: null,
  descontoValor: null, formaPagamento: 'DINHEIRO', parcelas: 1, valorRecebido: 20, ...extra,
});

async function mensagem(r: Response) {
  return (await r.json()).mensagem;
}

describe('servidor mock: regras da Fase 3 iguais às da API', () => {
  let bruno: string;

  beforeEach(async () => {
    localStorage.clear();
    reiniciarMock();
    bruno = await login('bruno@petvetfarma.dev');
  });

  it('sem caixa aberto não vende; abrir duas vezes dá 409', async () => {
    expect((await responderMock('/caixa/atual', get(bruno))).status).toBe(204);
    const semCaixa = await responderMock('/vendas', post(venda({}), bruno));
    expect(semCaixa.status).toBe(422);
    expect(await mensagem(semCaixa)).toBe('nenhum caixa aberto: abra o caixa primeiro');
    expect((await responderMock('/caixa/abrir', post({ valorAbertura: 100 }, bruno))).status).toBe(201);
    const deNovo = await responderMock('/caixa/abrir', post({ valorAbertura: 100 }, bruno));
    expect(deNovo.status).toBe(409);
    expect(await mensagem(deNovo)).toBe('já existe um caixa aberto');
  });

  it('dia completo: venda com troco, sangria e fechamento com diferença', async () => {
    await responderMock('/caixa/abrir', post({ valorAbertura: 100 }, bruno));
    const r = await responderMock('/vendas', post(venda({}), bruno));
    expect(r.status).toBe(201);
    const v = await r.json();
    expect(v.total).toBe(17.8);
    expect(v.troco).toBe(2.2);
    expect(v.taxaValor).toBeNull(); // funcionário não vê taxa

    const sangriaDemais = await responderMock('/caixa/lancamentos', post({ tipo: 'SANGRIA', valor: 200, motivo: 'banco' }, bruno));
    expect(sangriaDemais.status).toBe(422);
    expect(await mensagem(sangriaDemais)).toBe('sangria maior que o dinheiro no caixa: há R$ 117,80');
    const caixa = await (await responderMock('/caixa/lancamentos', post({ tipo: 'SANGRIA', valor: 50, motivo: 'banco' }, bruno))).json();
    expect(caixa.dinheiroEsperado).toBe(67.8);

    const semExplicar = await responderMock('/caixa/fechar', post({ valorContado: 67, justificativa: null }, bruno));
    expect(await mensagem(semExplicar)).toBe('o dinheiro contado difere do esperado em -R$ 0,80: explique a diferença');
    const fechado = await responderMock('/caixa/fechar', post({ valorContado: 67, justificativa: 'troco errado' }, bruno));
    expect(fechado.status).toBe(200);
    expect((await fechado.json()).diferenca).toBe(-0.8);
  });

  it('não vende lote vencido: o vermífugo só tem 6 unidades na validade', async () => {
    await responderMock('/caixa/abrir', post({ valorAbertura: 0 }, bruno));
    const r = await responderMock('/vendas', post(venda({ itens: [{ produtoId: 6, quantidade: 7, receitaConferida: false }],
      formaPagamento: 'PIX', valorRecebido: null }), bruno));
    expect(r.status).toBe(422);
    expect(await mensagem(r)).toBe('estoque insuficiente de Vermífugo gatos 2 comprimidos: há 6 un.');
  });

  it('produto com receita exige conferência; FEFO baixa do lote que vence antes', async () => {
    await responderMock('/caixa/abrir', post({ valorAbertura: 0 }, bruno));
    const sem = await responderMock('/vendas', post(venda({ itens: [{ produtoId: 7, quantidade: 1, receitaConferida: false }],
      formaPagamento: 'PIX', valorRecebido: null }), bruno));
    expect(await mensagem(sem)).toBe('o produto Amoxicilina veterinária 250 mg exige receita: confira a receita antes de vender');

    const ok = await responderMock('/vendas', post(venda({ itens: [{ produtoId: 5, quantidade: 4, receitaConferida: false }],
      formaPagamento: 'DEBITO', valorRecebido: null }), bruno));
    expect(ok.status).toBe(201);
    const estoque = await (await responderMock('/estoque/produtos/5', get(bruno))).json();
    expect(Object.fromEntries(estoque.lotes.map((l: { codigo: string; quantidade: number }) => [l.codigo, l.quantidade])))
      .toEqual({ AP2405: 9 });
    const motivo = `venda #${(await ok.json()).id}`;
    expect(estoque.movimentacoes.filter((m: { motivo: string }) => m.motivo === motivo)).toHaveLength(2);
  });

  it('desconto acima de 10% só com o dono, e só o dono vê a taxa', async () => {
    await responderMock('/caixa/abrir', post({ valorAbertura: 0 }, bruno));
    const pedido = venda({ itens: [{ produtoId: 1, quantidade: 1, receitaConferida: false }], descontoTipo: 'PERCENTUAL',
      descontoValor: 15, formaPagamento: 'CREDITO', parcelas: 3, valorRecebido: null });
    const funcionario = await responderMock('/vendas', post(pedido, bruno));
    expect(await mensagem(funcionario)).toBe('desconto acima de 10% só com o dono');
    const dono = await login('dono@petvetfarma.dev');
    const r = await responderMock('/vendas', post(pedido, dono));
    expect(r.status).toBe(201);
    const v = await r.json();
    expect(v.total).toBe(161.41); // 189,90 − 28,49 (15% = 28,485: meio centavo sobe)
    expect(v.taxaPercentual).toBe(6.09);
  });

  it('parcelas só no crédito', async () => {
    await responderMock('/caixa/abrir', post({ valorAbertura: 0 }, bruno));
    const r = await responderMock('/vendas', post(venda({ formaPagamento: 'PIX', parcelas: 2, valorRecebido: null }), bruno));
    expect(await mensagem(r)).toBe('parcelas só no crédito');
  });

  it('taxas: 400 antes do 403, e só o dono altera', async () => {
    const invalida = await responderMock('/taxas-cartao', post([{ forma: 'DEBITO', parcelas: 1, percentual: 120 }], bruno, 'PUT'));
    expect(invalida.status).toBe(400);
    expect(await mensagem(invalida)).toBe('percentual: a taxa precisa ser menor que 100%');
    expect((await responderMock('/taxas-cartao', post([{ forma: 'DEBITO', parcelas: 1, percentual: 2 }], bruno, 'PUT'))).status).toBe(403);
    const dono = await login('dono@petvetfarma.dev');
    const pix = await responderMock('/taxas-cartao', post([{ forma: 'PIX', parcelas: 1, percentual: 1 }], dono, 'PUT'));
    expect(await mensagem(pix)).toBe('taxa só existe para DEBITO ou CREDITO');
    const ok = await responderMock('/taxas-cartao', post([{ forma: 'DEBITO', parcelas: 1, percentual: 1.5 }], dono, 'PUT'));
    expect(ok.status).toBe(200);
  });

  it('veterinária e cliente não usam o caixa', async () => {
    const paula = await login('paula@petvetfarma.dev');
    expect((await responderMock('/caixa/atual', get(paula))).status).toBe(403);
    expect((await responderMock('/caixa/atual')).status).toBe(401);
  });
});
