import { reiniciarMock, responderMock } from './servidor';
import { SENHA_DEMO } from './dados';

const comToken = (token?: string): Record<string, string> => (token ? { Authorization: `Bearer ${token}` } : {});
const post = (corpo: unknown, token?: string): RequestInit => ({
  method: 'POST',
  headers: { 'Content-Type': 'application/json', ...comToken(token) },
  body: corpo === undefined ? undefined : JSON.stringify(corpo),
});
const get = (token?: string): RequestInit => ({ headers: comToken(token) });

async function login(email: string): Promise<string> {
  const resposta = await responderMock('/auth/login', post({ email, senha: SENHA_DEMO }));
  return (await resposta.json()).token;
}
const mensagem = async (r: Response) => (await r.json()).mensagem;
const json = async (r: Response) => r.json();

/** Próximo dia útil (sem domingo) a partir de amanhã, em AAAA-MM-DD local. */
function diaDeRetirada(): string {
  const d = new Date();
  d.setDate(d.getDate() + 1);
  if (d.getDay() === 0) d.setDate(d.getDate() + 1);
  return d.toLocaleDateString('sv-SE');
}
const PIX = { metodo: 'PIX', simularRecusa: false };
const entrega = (itens: unknown[], extra: Record<string, unknown> = {}) =>
  ({ tipo: 'ENTREGA', itens, dataRetirada: null, usarCredito: false, pagamento: PIX, ...extra });
const reserva = (itens: unknown[], extra: Record<string, unknown> = {}) =>
  ({ tipo: 'RETIRADA', itens, dataRetirada: diaDeRetirada(), usarCredito: false, pagamento: PIX, ...extra });

async function estoqueDe(token: string, produtoId: number): Promise<number> {
  return (await json(await responderMock(`/estoque/produtos/${produtoId}`, get(token)))).saldo;
}

describe('servidor mock: loja online da Fase 4 igual à API', () => {
  let ana: string;
  let bruno: string;

  beforeEach(async () => {
    vi.useRealTimers();
    localStorage.clear();
    reiniciarMock();
    ana = await login('ana@petvetfarma.dev');
    bruno = await login('bruno@petvetfarma.dev');
  });

  afterEach(() => vi.useRealTimers());

  it('entrega vai de recebido a entregue, baixa estoque, avisa a cada passo e entra no comprar de novo', async () => {
    const antes = await estoqueDe(bruno, 4);
    const r = await responderMock('/pedidos', post(entrega([{ produtoId: 4, quantidade: 2 }]), ana));
    expect(r.status).toBe(201);
    const p = await json(r);
    expect([p.status, p.subtotal, p.frete, p.total, p.pagoOnline]).toEqual(['RECEBIDO', 17.8, 5, 22.8, 22.8]);
    expect(p.proximoStatus).toBeNull(); // cliente não vê o próximo passo da equipe
    expect(await estoqueDe(bruno, 4)).toBe(antes - 2);

    for (const esperado of ['SEPARANDO', 'SAIU_PARA_ENTREGA', 'ENTREGUE']) {
      const a = await responderMock(`/pedidos/${p.id}/avancar`, post(undefined, bruno));
      expect((await json(a)).status).toBe(esperado);
    }
    const deNovo = await responderMock(`/pedidos/${p.id}/avancar`, post(undefined, bruno));
    expect(deNovo.status).toBe(422);
    expect(await mensagem(deNovo)).toBe('o pedido já está entregue');

    const avisos = await json(await responderMock('/notificacoes', get(ana)));
    expect(avisos.naoLidas).toBe(4);
    expect(avisos.avisos[0].texto).toBe(`Pedido #${p.id} entregue. Obrigado!`);
    expect((await responderMock('/notificacoes/lidas', post(undefined, ana))).status).toBe(204);
    expect((await json(await responderMock('/notificacoes', get(ana)))).naoLidas).toBe(0);

    const recompra = await json(await responderMock('/pedidos/comprar-de-novo', get(ana)));
    expect(recompra.map((x: { produto: { id: number } }) => x.produto.id)).toContain(4);
  });

  it('CEP: dentro e fora da área, sem login; CEP torto é 422', async () => {
    expect(await json(await responderMock('/entrega/cep/05815-000', get()))).toEqual(
      { cep: '05815-000', atende: true, regiao: 'Jardim São João', frete: 5 });
    expect((await json(await responderMock('/entrega/cep/01001000', get()))).atende).toBe(false);
    const torto = await responderMock('/entrega/cep/123', get());
    expect(torto.status).toBe(422);
    expect(await mensagem(torto)).toBe('CEP precisa ter 8 dígitos');
  });

  it('reserva cancelada: estoque volta, sinal de 20% vira crédito que paga o próximo pedido e volta se ele cair', async () => {
    const antes = await estoqueDe(bruno, 1);
    const r = await json(await responderMock('/pedidos', post(reserva([{ produtoId: 1, quantidade: 1 }]), ana)));
    expect([r.status, r.total, r.sinal, r.restante, r.pagoOnline]).toEqual(['RESERVADO', 189.9, 37.98, 151.92, 37.98]);
    expect(await estoqueDe(bruno, 1)).toBe(antes - 1);

    const cancelada = await json(await responderMock(`/pedidos/${r.id}/cancelar`, post(undefined, ana)));
    expect(cancelada.status).toBe('CANCELADO');
    expect(await estoqueDe(bruno, 1)).toBe(antes);
    expect((await json(await responderMock('/pedidos/credito', get(ana)))).saldo).toBe(37.98);

    const comCredito = await json(await responderMock('/pedidos',
      post(entrega([{ produtoId: 4, quantidade: 2 }], { usarCredito: true, pagamento: null }), ana)));
    expect([comCredito.creditoUsado, comCredito.pagoOnline, comCredito.metodoOnline]).toEqual([22.8, 0, null]);
    expect((await json(await responderMock('/pedidos/credito', get(ana)))).saldo).toBe(15.18);

    await responderMock(`/pedidos/${comCredito.id}/cancelar`, post(undefined, ana));
    expect((await json(await responderMock('/pedidos/credito', get(ana)))).saldo).toBe(37.98);
    const deNovo = await responderMock(`/pedidos/${comCredito.id}/cancelar`, post(undefined, ana));
    expect(await mensagem(deNovo)).toBe('o pedido está cancelado e não pode ir para cancelado');
  });

  it('pagamento recusado não cria pedido nem mexe no estoque', async () => {
    const antes = await estoqueDe(bruno, 4);
    const r = await responderMock('/pedidos', post(entrega([{ produtoId: 4, quantidade: 1 }], { pagamento: { metodo: 'CARTAO', simularRecusa: true } }), ana));
    expect(r.status).toBe(422);
    expect(await mensagem(r)).toBe('pagamento recusado pela operadora (simulação)');
    expect(await estoqueDe(bruno, 4)).toBe(antes);
    expect(await json(await responderMock('/pedidos/meus', get(ana)))).toEqual([]);
    const semPagar = await responderMock('/pedidos', post(entrega([{ produtoId: 4, quantidade: 1 }], { pagamento: null }), ana));
    expect(await mensagem(semPagar)).toBe('escolha como pagar: Pix ou cartão');
  });

  it('retirada no balcão exige caixa aberto e entra no dinheiro esperado do caixa', async () => {
    const r = await json(await responderMock('/pedidos', post(reserva([{ produtoId: 4, quantidade: 5 }]), ana)));
    expect([r.total, r.sinal, r.restante]).toEqual([44.5, 8.9, 35.6]);
    const semCaixa = await responderMock(`/pedidos/${r.id}/retirada`, post({ formaPagamento: 'DINHEIRO', parcelas: 1, valorRecebido: 50 }, bruno));
    expect(await mensagem(semCaixa)).toBe('nenhum caixa aberto: abra o caixa primeiro');
    await responderMock('/caixa/abrir', post({ valorAbertura: 100 }, bruno));
    const avancar = await responderMock(`/pedidos/${r.id}/avancar`, post(undefined, bruno));
    expect(await mensagem(avancar)).toBe('reserva não avança por aqui: registre a retirada no balcão');

    const retirada = await json(await responderMock(`/pedidos/${r.id}/retirada`,
      post({ formaPagamento: 'DINHEIRO', parcelas: 1, valorRecebido: 50 }, bruno)));
    expect([retirada.status, retirada.retiradaValor, retirada.retiradaTroco]).toEqual(['RETIRADO', 35.6, 14.4]);
    const caixa = await json(await responderMock('/caixa/atual', get(bruno)));
    expect(caixa.dinheiroEsperado).toBe(135.6);
  });

  it('reserva que passou do dia expira sozinha e o sinal vira crédito', async () => {
    const r = await json(await responderMock('/pedidos', post(reserva([{ produtoId: 4, quantidade: 5 }]), ana)));
    vi.useFakeTimers({ toFake: ['Date'] });
    vi.setSystemTime(new Date(Date.now() + 9 * 86_400_000));
    const anaDepois = await login('ana@petvetfarma.dev');
    const meus = await json(await responderMock('/pedidos/meus', get(anaDepois)));
    expect(meus[0]).toMatchObject({ id: r.id, status: 'EXPIRADO' });
    const credito = await json(await responderMock('/pedidos/credito', get(anaDepois)));
    expect(credito.saldo).toBe(8.9);
    expect(credito.extrato[0].motivo).toBe(`sinal da reserva #${r.id} (expirada)`);
  });

  it('regras, validação e permissões na mesma ordem da API', async () => {
    expect((await responderMock('/pedidos', post(entrega([]), undefined))).status).toBe(401);
    const vazio = await responderMock('/pedidos', post(entrega([]), ana));
    expect(vazio.status).toBe(400);
    expect(await mensagem(vazio)).toBe('itens: o carrinho está vazio');
    const equipe = await responderMock('/pedidos', post(entrega([{ produtoId: 4, quantidade: 1 }]), bruno));
    expect(equipe.status).toBe(403);

    const casos: [unknown, string][] = [
      [entrega([{ produtoId: 7, quantidade: 1 }]), 'o produto Amoxicilina veterinária 250 mg exige receita: compre no balcão, com a receita em mãos'],
      [entrega([{ produtoId: 4, quantidade: 1 }, { produtoId: 4, quantidade: 2 }]), 'o mesmo produto aparece duas vezes: junte as quantidades'],
      [entrega([{ produtoId: 1, quantidade: 99 }]), 'estoque insuficiente de Ração Premium Cães Adultos 15 kg: há 8 un.'],
      [reserva([{ produtoId: 4, quantidade: 1 }], { dataRetirada: null }), 'escolha o dia da retirada'],
      [entrega([{ produtoId: 999, quantidade: 1 }]), 'produto não encontrado'],
      [reserva([{ produtoId: 2, quantidade: 1 }]), 'valor pequeno demais para reservar: aumente a quantidade'],
    ];
    for (const [corpo, esperado] of casos) {
      const r = await responderMock('/pedidos', post(corpo, ana));
      expect(r.status).toBe(422);
      expect(await mensagem(r)).toBe(esperado);
    }

    const p = await json(await responderMock('/pedidos', post(entrega([{ produtoId: 4, quantidade: 1 }]), ana)));
    const paula = await login('paula@petvetfarma.dev');
    expect((await responderMock(`/pedidos/${p.id}`, get(paula))).status).toBe(403);
    expect((await responderMock(`/pedidos/${p.id}/avancar`, post(undefined, ana))).status).toBe(403);
    expect((await responderMock('/pedidos/999', get(bruno))).status).toBe(404);
    const equipeVe = await json(await responderMock(`/pedidos/${p.id}`, get(bruno)));
    expect(equipeVe.proximoStatus).toBe('SEPARANDO');
    expect((await json(await responderMock('/pedidos', get(bruno)))).map((x: { id: number }) => x.id)).toContain(p.id);
  });
});
