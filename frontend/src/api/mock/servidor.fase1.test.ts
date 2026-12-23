import { reiniciarMock, responderMock } from './servidor';
import { SENHA_DEMO } from './dados';

const post = (corpo: unknown, token?: string): RequestInit => ({
  method: 'POST',
  headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}) },
  body: JSON.stringify(corpo),
});
const get = (token: string): RequestInit => ({ headers: { Authorization: `Bearer ${token}` } });

async function login(email: string): Promise<{ token: string; usuario: { id: number; clienteId: number | null } }> {
  const resposta = await responderMock('/auth/login', post({ email, senha: SENHA_DEMO }));
  expect(resposta.status).toBe(200);
  return resposta.json();
}

const endereco = { cep: '05815000', logradouro: 'Rua A', numero: '10', bairro: 'Jardim São João', cidade: 'São Paulo', uf: 'SP' };

describe('servidor mock: regras da Fase 1 iguais às da API', () => {
  beforeEach(() => {
    localStorage.clear();
    reiniciarMock();
  });

  it('login errado devolve 401 com a mesma mensagem da API', async () => {
    const resposta = await responderMock('/auth/login', post({ email: 'ana@petvetfarma.dev', senha: 'errada123' }));
    expect(resposta.status).toBe(401);
    expect((await resposta.json()).mensagem).toBe('email ou senha inválidos');
  });

  it('bloqueia o login depois de 5 erros seguidos (429 + Retry-After)', async () => {
    for (let i = 0; i < 5; i++) await responderMock('/auth/login', post({ email: 'ana@petvetfarma.dev', senha: 'errada123' }));
    const resposta = await responderMock('/auth/login', post({ email: 'ana@petvetfarma.dev', senha: SENHA_DEMO }));
    expect(resposta.status).toBe(429);
    expect(resposta.headers.get('Retry-After')).not.toBeNull();
  });

  it('cadastro valida CPF e recusa CPF de cliente que já existe no balcão', async () => {
    const base = { nome: 'Joana', email: 'joana@exemplo.com', senha: 'senha12345', telefone: '11912345678', endereco };
    const invalido = await responderMock('/auth/cadastro', post({ ...base, cpf: '11111111111' }));
    expect(invalido.status).toBe(400);
    expect((await invalido.json()).mensagem).toContain('cpf: cpf inválido');

    const doBalcao = await responderMock('/auth/cadastro', post({ ...base, cpf: '52998224725' }));
    expect(doBalcao.status).toBe(409);
    expect((await doBalcao.json()).mensagem).toBe('cpf já cadastrado na loja, peça no balcão para ativar sua conta');
  });

  it('cliente só vê os próprios dados (403 nos dados de outro cliente)', async () => {
    const ana = await login('ana@petvetfarma.dev');
    const proprio = await responderMock(`/clientes/${ana.usuario.clienteId}`, get(ana.token));
    expect(proprio.status).toBe(200);

    const outro = await responderMock(`/clientes/${(ana.usuario.clienteId ?? 0) + 1}`, get(ana.token));
    expect(outro.status).toBe(403);
    expect((await outro.json()).mensagem).toBe('você só pode acessar os seus próprios dados');
  });

  it('só o dono gerencia a equipe e veterinário exige CRMV', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    expect((await responderMock('/equipe', get(bruno.token))).status).toBe(403);

    const dono = await login('dono@petvetfarma.dev');
    const semCrmv = await responderMock('/equipe', post({ nome: 'Vet', email: 'vet2@exemplo.com', senha: 'senha12345', perfil: 'VETERINARIO' }, dono.token));
    expect(semCrmv.status).toBe(422);
    expect((await semCrmv.json()).mensagem).toBe('crmv é obrigatório para veterinário');
  });

  it('balcão busca cliente pelo começo do CPF', async () => {
    const bruno = await login('bruno@petvetfarma.dev');
    const resposta = await responderMock('/clientes?busca=529', get(bruno.token));
    const lista = await resposta.json();
    expect(lista.map((c: { nome: string }) => c.nome)).toContain('Carlos Lima');
  });

  it('valida o corpo antes da posse, na mesma ordem da API (400 antes de 403)', async () => {
    const ana = await login('ana@petvetfarma.dev');
    const outroCliente = (ana.usuario.clienteId ?? 0) + 1;
    const resposta = await responderMock(`/clientes/${outroCliente}/pets`, post({}, ana.token));
    expect(resposta.status).toBe(400);
  });

  it('senha com acento é medida em bytes, como no BCrypt da API', async () => {
    const resposta = await responderMock('/auth/cadastro', post({
      nome: 'Joana', email: 'bytes@exemplo.com', senha: 'ç'.repeat(40), cpf: '39053344705', telefone: '11912345678', endereco,
    }));
    expect(resposta.status).toBe(400);
    expect((await resposta.json()).mensagem).toContain('letras com acento contam 2');
  });
});
