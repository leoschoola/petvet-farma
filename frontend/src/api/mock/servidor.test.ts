import { reiniciarMock, responderMock } from './servidor';

beforeEach(() => reiniciarMock());

describe('servidor mock', () => {
  it('GET /loja devolve 200 com os dados da loja', async () => {
    const resposta = await responderMock('/loja');
    expect(resposta.status).toBe(200);
    const corpo = await resposta.json();
    expect(corpo.nome).toBe('PetVet Farma');
    expect(corpo.links.whatsapp).toBe('https://wa.me/551158510836');
  });

  it('rota protegida devolve 401 no mesmo formato da API', async () => {
    const resposta = await responderMock('/pets', { method: 'GET' });
    expect(resposta.status).toBe(401);
    const corpo = await resposta.json();
    expect(corpo).toMatchObject({ status: 401, mensagem: 'autenticação necessária', caminho: '/pets' });
  });

  it('escrita em /loja sem login devolve 401', async () => {
    const resposta = await responderMock('/loja', { method: 'POST' });
    expect(resposta.status).toBe(401);
  });
});
