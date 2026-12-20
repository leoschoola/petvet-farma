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

const novoProduto = { nome: 'Shampoo neutro', descricao: null, categoriaId: 3, codigoBarras: null, especie: null, tipoVenda: 'UNIDADE',
  preco: 19.9, exigeReceita: false, controlaValidade: false, estoqueMinimo: 2 };

describe('servidor mock: regras da Fase 2 iguais às da API', () => {
  beforeEach(() => {
    localStorage.clear();
    reiniciarMock();
  });

  it('catálogo é público e não mostra custo nem quantidade', async () => {
    const resposta = await responderMock('/produtos?busca=granel');
    expect(resposta.status).toBe(200);
    const produtos = await resposta.json();
    expect(produtos.length).toBe(2);
    expect(produtos[0]).not.toHaveProperty('saldo');
    expect(produtos[0]).not.toHaveProperty('custoUnitario');
    expect(produtos[0].estoqueMinimo).toBeNull();
  });

  it('calcula o preço do granel por gramas (350 g de R$ 24,90/kg = R$ 8,72)', async () => {
    const resposta = await responderMock('/produtos/2/preco?quantidade=350');
    expect((await resposta.json()).total).toBe(8.72);
  });

  it('baixa sem lote sai pelo FEFO: primeiro o lote que vence antes', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const resposta = await responderMock('/estoque/baixas', post({ produtoId: 5, quantidade: 4, tipo: 'PERDA', loteId: null, motivo: 'caiu' }, bruno));
    expect(resposta.status).toBe(201);
    const estoque = await resposta.json();
    const porLote = Object.fromEntries(estoque.lotes.map((l: { codigo: string; quantidade: number }) => [l.codigo, l.quantidade]));
    expect(porLote).toEqual({ AP2405: 9 }); // AP2301 zerou e some da lista
  });

  it('recusa baixa maior que o saldo e não mexe no estoque', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const resposta = await responderMock('/estoque/baixas', post({ produtoId: 9, quantidade: 5, tipo: 'PERDA', loteId: null, motivo: 'x' }, bruno));
    expect(resposta.status).toBe(422);
    expect((await resposta.json()).mensagem).toBe('estoque insuficiente: há 4');
    const detalhe = await (await responderMock('/estoque/produtos/9', get(bruno))).json();
    expect(detalhe.saldo).toBe(4);
  });

  it('produto com validade exige lote e validade na entrada', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const resposta = await responderMock('/estoque/entradas', post({ produtoId: 7, quantidade: 2, lote: null, validade: null }, bruno));
    expect(resposta.status).toBe(422);
    expect((await resposta.json()).mensagem).toBe('este produto controla validade: informe lote e validade');
  });

  it('custo aparece só para o dono', async () => {
    const dono = await login('dono@petvetfarma.dev');
    const bruno = await login('bruno@petvetfarma.dev');
    await responderMock('/estoque/entradas', post({ produtoId: 1, quantidade: 2, custoUnitario: 120.5 }, bruno));
    const doDono = await (await responderMock('/estoque/produtos/1', get(dono))).json();
    const doBruno = await (await responderMock('/estoque/produtos/1', get(bruno))).json();
    expect(doDono.movimentacoes[0].custoUnitario).toBe(120.5);
    expect(doBruno.movimentacoes[0].custoUnitario).toBeNull();
  });

  it('veterinária consulta o estoque mas não movimenta; cliente nem consulta', async () => {
    const paula = await login('paula@petvetfarma.dev');
    const ana = await login('ana@petvetfarma.dev');
    expect((await responderMock('/estoque', get(paula))).status).toBe(200);
    const baixa = await responderMock('/estoque/baixas', post({ produtoId: 1, quantidade: 1, tipo: 'PERDA', loteId: null, motivo: 'x' }, paula));
    expect(baixa.status).toBe(403);
    expect((await responderMock('/estoque', get(ana))).status).toBe(403);
  });

  it('corpo inválido dá 400 antes do 403, como na API', async () => {
    const paula = await login('paula@petvetfarma.dev');
    const resposta = await responderMock('/produtos', post({ ...novoProduto, nome: '' }, paula));
    expect(resposta.status).toBe(400);
  });

  it('recusa código de barras inválido e repetido', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const invalido = await responderMock('/produtos', post({ ...novoProduto, codigoBarras: '7891000000015' }, bruno));
    expect(invalido.status).toBe(400);
    expect((await invalido.json()).mensagem).toContain('código de barras inválido');
    const repetido = await responderMock('/produtos', post({ ...novoProduto, codigoBarras: '7891000000014' }, bruno));
    expect(repetido.status).toBe(409);
  });

  it('aceita preço com 2 casas sem erro de arredondamento do JavaScript', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const resposta = await responderMock('/produtos', post({ ...novoProduto, preco: 0.29 }, bruno));
    expect(resposta.status).toBe(201);
    const tresCasas = await responderMock('/produtos', post({ ...novoProduto, preco: 1.999 }, bruno));
    expect(tresCasas.status).toBe(400);
  });

  it('foto: aceita PNG e recusa HTML disfarçado', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const enviar = (bytes: Uint8Array, nome: string, tipo: string) => {
      const corpo = new FormData();
      corpo.append('arquivo', new File([bytes as BlobPart], nome, { type: tipo }));
      return responderMock('/produtos/1/imagem', { method: 'PUT', headers: comToken(bruno), body: corpo });
    };
    const png = new Uint8Array([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0]);
    expect((await enviar(png, 'foto.png', 'image/png')).status).toBe(204);
    const html = new TextEncoder().encode('<html><script>alert(1)</script></html>');
    const recusa = await enviar(html, 'foto.png', 'image/png');
    expect(recusa.status).toBe(422);
    expect((await recusa.json()).mensagem).toBe('a imagem precisa ser JPEG, PNG ou WebP');
  });

  it('alertas trazem lote vencido e produto abaixo do mínimo', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const alertas = await (await responderMock('/estoque/alertas?dias=30', get(bruno))).json();
    const vencido = alertas.validade.find((a: { lote: string }) => a.lote === 'VG118');
    expect(vencido.dias).toBe(-5);
    expect(vencido.tipoVenda).toBe('UNIDADE');
    expect(alertas.reposicao.map((i: { nome: string }) => i.nome)).toContain('Areia higiênica 4 kg');
  });
});
