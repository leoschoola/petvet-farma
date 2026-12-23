import { SENHA_DEMO } from './dados';
import { reiniciarMock, responderMock } from './servidor';

const comToken = (token?: string): Record<string, string> => (token ? { Authorization: `Bearer ${token}` } : {});
const enviar = (method: string, corpo: unknown, token: string): RequestInit => ({
  method, headers: { 'Content-Type': 'application/json', ...comToken(token) }, body: JSON.stringify(corpo),
});
const post = (url: string, corpo: unknown, token: string) => responderMock(url, enviar('POST', corpo, token));
const put = (url: string, corpo: unknown, token: string) => responderMock(url, enviar('PUT', corpo, token));
const get = (url: string, token: string) => responderMock(url, { headers: comToken(token) });
const mensagem = async (r: Response) => (await r.json()).mensagem;

async function login(email: string): Promise<string> {
  const r = await responderMock('/auth/login', { method: 'POST', body: JSON.stringify({ email, senha: SENHA_DEMO }) });
  return (await r.json()).token;
}
const dia = (dias: number) => {
  const d = new Date();
  d.setDate(d.getDate() + dias);
  return d.toLocaleDateString('sv-SE');
};
const SOAP = { queixa: 'coceira', avaliacao: 'dermatite', plano: 'banho', proximosPassos: 'rever em 10 dias' };
const THOR = 1;
const TRAMADOL = 11;

describe('servidor mock: clínica da Fase 5 igual à API', () => {
  let ana: string;
  let bruno: string;
  let paula: string;
  let dono: string;

  beforeEach(async () => {
    localStorage.clear();
    reiniciarMock();
    [ana, bruno, paula, dono] = await Promise.all(['ana', 'bruno', 'paula', 'dono'].map((n) => login(`${n}@petvetfarma.dev`)));
  });

  const abrir = async (tipo = 'CONSULTA', petId = THOR): Promise<number> =>
    (await (await post(`/pets/${petId}/atendimentos`, { tipo }, paula)).json()).id;

  it('rascunho, versão velha, assinatura e adendo', async () => {
    const id = await abrir();
    expect(await mensagem(await post(`/atendimentos/${id}/assinar`, { versao: 0 }, paula))).toBe('preencha a avaliação e o plano antes de assinar');
    expect((await (await put(`/atendimentos/${id}`, { versao: 0, ...SOAP }, paula)).json()).versao).toBe(1);
    const velha = await put(`/atendimentos/${id}`, { versao: 0, ...SOAP }, paula);
    expect(velha.status).toBe(409);
    expect((await get(`/atendimentos/${id}`, ana)).status).toBe(404);
    expect((await get(`/atendimentos/${id}/declaracao`, ana)).status).toBe(404);
    expect((await get(`/atendimentos/${id}/declaracao`, bruno)).status).toBe(422);
    const assinado = await (await post(`/atendimentos/${id}/assinar`, { versao: 1 }, paula)).json();
    expect([assinado.status, assinado.crmv, assinado.podeEditar]).toEqual(['ASSINADO', 'CRMV-SP 00000', false]);
    expect((await put(`/atendimentos/${id}`, { versao: 2, ...SOAP }, paula)).status).toBe(422);
    const adendo = await post(`/atendimentos/${id}/adendos`, { texto: 'exame normal' }, paula);
    expect(adendo.status).toBe(201);
    expect((await adendo.json()).adendos).toHaveLength(1);
    expect((await get(`/atendimentos/${id}`, ana)).status).toBe(200);
    for (const outro of [bruno, dono]) expect((await get(`/atendimentos/${id}`, outro)).status).toBe(403);
  });

  it('cirurgia só com termo assinado, e recusa com duas testemunhas', async () => {
    const id = await abrir('CIRURGIA');
    const termo = { tipo: 'CIRURGIA', procedimento: 'castração', riscos: 'anestesia', status: 'ASSINADO', responsavelNome: 'Ana' };
    await put(`/atendimentos/${id}`, { versao: 0, ...SOAP }, paula);
    expect(await mensagem(await post(`/atendimentos/${id}/assinar`, { versao: 1 }, paula)))
      .toBe('cirurgia só com o termo de consentimento assinado pelo tutor');
    expect((await post(`/pets/${THOR}/termos`, { ...termo, status: 'RECUSADO' }, paula)).status).toBe(422);
    const { id: termoId } = await (await post(`/pets/${THOR}/termos`, termo, paula)).json();
    await put(`/atendimentos/${id}`, { versao: 1, ...SOAP, termoId }, paula);
    expect((await post(`/atendimentos/${id}/assinar`, { versao: 2 }, paula)).status).toBe(200);
    const outra = await abrir('CIRURGIA');
    expect(await mensagem(await put(`/atendimentos/${outra}`, { versao: 0, ...SOAP, termoId }, paula)))
      .toBe('este termo já foi usado em outro atendimento: registre um novo');
  });

  it('vacina valida espécie e só a dose mais recente gera lembrete', async () => {
    expect(await mensagem(await post(`/pets/${THOR}/vacinas`, { tipo: 'V4', aplicadaEm: dia(0) }, paula))).toBe('a vacina V4 (felina) não é para cães');
    const antes = await (await get('/vacinas/proximas?dias=30', bruno)).json();
    expect(antes.map((v: { tipo: string; atrasada: boolean }) => [v.tipo, v.atrasada])).toEqual([['ANTIRRABICA', true], ['V10', false]]);
    const nova = await (await post(`/pets/${THOR}/vacinas`, { tipo: 'V10', aplicadaEm: dia(0) }, paula)).json();
    expect(nova.proximaDose).toBe(dia(365));
    expect(await (await get('/vacinas/proximas?dias=30', bruno)).json()).toHaveLength(1);

    // Anulada: a dose anterior volta a valer, e o tutor não vê o registro errado.
    const url = `/vacinas/${nova.id}/anular`;
    expect((await post(url, { motivo: 'engano' }, bruno)).status).toBe(403);
    expect((await (await post(url, { motivo: 'era outro pet' }, paula)).json()).motivoAnulacao).toBe('era outro pet');
    expect((await post(url, { motivo: 'de novo' }, paula)).status).toBe(409);
    expect(await (await get('/vacinas/proximas?dias=30', bruno)).json()).toHaveLength(2);
    expect(await (await get(`/pets/${THOR}/vacinas`, ana)).json()).toHaveLength(2);
    // V8 renova o lembrete da V10: são do mesmo grupo.
    await post(`/pets/${THOR}/vacinas`, { tipo: 'V8', aplicadaEm: dia(0) }, paula);
    expect(await (await get('/vacinas/proximas?dias=30', bruno)).json()).toHaveLength(1);
  });

  it('exame só chega ao dono assinado e só entra na margem conferido', async () => {
    const id = await abrir();
    const a = await (await put(`/atendimentos/${id}`, { versao: 0, ...SOAP, exames: [{ exameTipoId: 1, parceiroId: 1 }] }, paula)).json();
    expect(await (await get('/exames', dono)).json()).toHaveLength(0);
    await post(`/atendimentos/${id}/assinar`, { versao: 1 }, paula);
    const url = `/exames/${a.exames[0].id}/conferir`;
    expect((await post(url, { parceiroId: 2, custo: 120 }, paula)).status).toBe(403);
    expect((await (await post(url, { parceiroId: 2, custo: 120 }, dono)).json()).margem).toBe(60);
    expect((await post(url, { parceiroId: 2, custo: 1 }, dono)).status).toBe(422);
    const margem = await (await get(`/exames/margem?de=${dia(-1)}&ate=${dia(1)}`, dono)).json();
    expect([margem.quantidade, margem.margem, margem.porParceiro[0].parceiro]).toEqual([1, 60, 'Raio-X Pet Móvel']);
  });

  it('controlado só sai com a receita, para o tutor certo e uma vez só', async () => {
    await post('/caixa/abrir', { valorAbertura: 0 }, bruno);
    const id = await abrir();
    const receita = { produtoId: TRAMADOL, quantidade: 2, posologia: '1 ao dia' };
    expect((await put(`/atendimentos/${id}`, { versao: 0, ...SOAP, prescricoes: [receita] }, paula)).status).toBe(422);
    await put(`/atendimentos/${id}`, { versao: 0, ...SOAP, prescricoes: [{ ...receita, numeroNotificacao: 'MAPA-1' }] }, paula);
    await post(`/atendimentos/${id}/assinar`, { versao: 1 }, paula);
    const lista = await (await get('/clientes/1/receitas', bruno)).json();
    const item = lista.find((r: { produtoId: number }) => r.produtoId === TRAMADOL);
    expect(item).toMatchObject({ vendida: false, numeroNotificacao: 'MAPA-1', quantidade: 2 });

    const venda = (clienteId: number, extra: object) => post('/vendas', { clienteId, formaPagamento: 'PIX',
      itens: [{ produtoId: TRAMADOL, quantidade: 2, ...extra }] }, bruno);
    expect(await mensagem(await venda(1, { receitaConferida: true }))).toContain('é controlado');
    expect(await mensagem(await venda(2, { prescricaoItemId: item.prescricaoItemId }))).toContain('outro cliente');
    expect((await venda(1, { prescricaoItemId: item.prescricaoItemId })).status).toBe(201);
    expect((await venda(1, { prescricaoItemId: item.prescricaoItemId })).status).toBe(409);
  });

  it('alertas salvos por outra tela não são apagados', async () => {
    const url = `/pets/${THOR}/ficha-clinica`;
    const salva = await (await put(url, { alergias: 'dipirona e látex', versao: 0 }, paula)).json();
    expect(salva.versao).toBe(1);
    expect((await put(url, { pendencias: 'raio-X', versao: 0 }, paula)).status).toBe(409);
  });

  it('só o dono tira um produto dos controlados', async () => {
    const p = await (await get(`/produtos/${TRAMADOL}`, dono)).json();
    const corpo = { nome: p.nome, categoriaId: p.categoria.id, tipoVenda: p.tipoVenda, preco: p.preco, exigeReceita: true, controlaValidade: true };
    expect((await put(`/produtos/${TRAMADOL}`, { ...corpo, controlado: false }, bruno)).status).toBe(403);
    expect((await (await put(`/produtos/${TRAMADOL}`, corpo, bruno)).json()).controlado).toBe(true);
    expect((await (await put(`/produtos/${TRAMADOL}`, { ...corpo, controlado: false }, dono)).json()).controlado).toBe(false);
  });

  it('documentos saem em PDF com a tabela de posições correta', async () => {
    const r = await get('/atendimentos/1/pdf', ana);
    expect(r.headers.get('Content-Type')).toBe('application/pdf');
    const bytes = new Uint8Array(await r.arrayBuffer());
    const texto = Array.from(bytes, (b) => String.fromCharCode(b)).join('');
    expect(texto.startsWith('%PDF-1.4')).toBe(true);
    expect(texto).toContain('displasia de quadril leve');
    const inicio = Number(texto.match(/startxref\n(\d+)/)?.[1]);
    expect(texto.slice(inicio, inicio + 4)).toBe('xref');
  });
});
