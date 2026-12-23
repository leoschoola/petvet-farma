import { SENHA_DEMO } from './dados';
import { reiniciarMock, responderMock } from './servidor';

const chamar = (method: string, url: string, token: string, corpo?: unknown) => responderMock(url, {
  method, headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }, body: corpo === undefined ? undefined : JSON.stringify(corpo),
});
const ler = async (url: string, token: string) => (await chamar('GET', url, token)).json();
const mensagemDe = async (r: Response) => (await r.json()).mensagem;

async function login(email: string): Promise<string> {
  const r = await responderMock('/auth/login', { method: 'POST', body: JSON.stringify({ email, senha: SENHA_DEMO }) });
  return (await r.json()).token;
}
const dia = (dias: number) => {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return d.toLocaleDateString('sv-SE');
};
const MARINA = 3;
const JOAO = 5;

describe('servidor mock: retenção e painel da Fase 6 iguais à API', () => {
  let ana: string;
  let bruno: string;
  let dono: string;

  beforeEach(async () => {
    localStorage.clear();
    reiniciarMock();
    [ana, bruno, dono] = await Promise.all(['ana', 'bruno', 'dono'].map((n) => login(`${n}@petvetfarma.dev`)));
  });

  it('só o dono vê painel, retenção e áreas', async () => {
    for (const url of [`/painel?de=${dia(-1)}&ate=${dia(0)}`, '/retencao/sumidos', '/retencao/mensagens', '/entrega/area']) {
      expect((await chamar('GET', url, bruno)).status).toBe(403);
      expect((await chamar('GET', url, dono)).status).toBe(200);
    }
  });

  it('sumidos por corte, e o convite entra na fila uma vez só', async () => {
    const nomes = async (dias: number) => (await ler(`/retencao/sumidos?dias=${dias}`, dono)).map((c: { cliente: string }) => c.cliente);
    expect(await nomes(30)).toEqual(['Marina Costa', 'Rafael Dias', 'João Pedro Alves']);
    expect(await nomes(60)).toEqual(['Rafael Dias', 'João Pedro Alves']);
    expect((await chamar('GET', '/retencao/sumidos?dias=45', dono)).status).toBe(422);

    expect((await chamar('POST', `/retencao/sumidos/${MARINA}/mensagem`, dono)).status).toBe(201);
    expect((await chamar('POST', `/retencao/sumidos/${MARINA}/mensagem`, dono)).status).toBe(409);
    expect((await ler('/retencao/sumidos', dono))[0].avisado).toBe(true);
    const semConsentimento = await chamar('POST', `/retencao/sumidos/${JOAO}/mensagem`, dono);
    expect(semConsentimento.status).toBe(422);
    expect(await mensagemDe(semConsentimento)).toBe('o cliente não aceitou receber mensagens pelo WhatsApp');
  });

  it('mensagem sai da fila, e quem retirou o consentimento não recebe', async () => {
    await chamar('POST', `/retencao/sumidos/${MARINA}/mensagem`, dono);
    expect((await ler('/retencao/mensagens', dono))[0].status).toBe('PENDENTE');
    expect((await ler('/retencao/mensagens?status=ENVIADA', dono))).toHaveLength(1);

    reiniciarMock();
    dono = await login('dono@petvetfarma.dev');
    await chamar('POST', `/retencao/sumidos/${MARINA}/mensagem`, dono);
    const marina = await ler(`/clientes/${MARINA}`, dono);
    await chamar('PUT', `/clientes/${MARINA}`, dono, { ...marina, consentimentoWhatsapp: false });
    await ler('/retencao/mensagens', dono);
    expect((await ler('/retencao/mensagens', dono)).find((m: { clienteId: number }) => m.clienteId === MARINA).status).toBe('CANCELADA');
  });

  it('pedido online entra no faturamento e avisa pelo WhatsApp', async () => {
    const url = `/painel?de=${dia(0)}&ate=${dia(0)}`;
    const antes = await ler(url, dono);
    expect((await chamar('POST', '/pedidos', ana, { tipo: 'ENTREGA', itens: [{ produtoId: 1, quantidade: 1 }], pagamento: { metodo: 'PIX' } })).status).toBe(201);
    const depois = await ler(url, dono);

    expect(depois.faturamento - antes.faturamento).toBeCloseTo(194.9);
    expect(depois.porOrigem).toEqual([{ origem: 'ENTREGA', quantidade: 1, total: 194.9 }]);
    expect(depois.produtos[0]).toMatchObject({ total: 189.9, custo: 142, margem: 47.9 });
    expect(depois.agora.entregasEmAndamento).toBe(1);
    expect((await ler('/retencao/mensagens', dono))[0]).toMatchObject({ tipo: 'PEDIDO', cliente: 'Ana Souza' });
  });

  it('painel traz todos os dias do período e deixa produto sem custo fora da margem', async () => {
    const p = await ler(`/painel?de=${dia(-29)}&ate=${dia(0)}`, dono);
    expect(p.porDia).toHaveLength(30);
    expect(p.liquido).toBeCloseTo(p.faturamento - p.taxas);
    expect(p.margemProdutos.semCusto).toBe(1);
    expect((await chamar('GET', `/painel?de=${dia(0)}&ate=${dia(-1)}`, dono)).status).toBe(422);
  });

  it('mudar a área muda a consulta de CEP', async () => {
    const atende = async () => (await ler('/entrega/cep/04900000', ana)).atende;
    expect(await atende()).toBe(false);
    expect((await chamar('PUT', '/entrega/area/04900', dono, { regiao: 'Teste' })).status).toBe(200);
    expect(await atende()).toBe(true);
    expect((await chamar('PUT', '/entrega/area/049', dono, { regiao: 'Teste' })).status).toBe(422);
    expect((await chamar('DELETE', '/entrega/area/04900', dono)).status).toBe(204);
    expect((await chamar('DELETE', '/entrega/area/04900', dono)).status).toBe(404);
  });
});
