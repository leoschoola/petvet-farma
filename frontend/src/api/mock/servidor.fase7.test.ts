import { SENHA_DEMO } from './dados';
import { reiniciarMock, responderMock } from './servidor';

const chamar = (method: string, url: string, token: string, corpo?: unknown) => responderMock(url, {
  method, headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }, body: corpo === undefined ? undefined : JSON.stringify(corpo),
});
const ler = async (url: string, token: string) => (await chamar('GET', url, token)).json();
const mensagemDe = async (r: Response) => (await r.json()).mensagem;
const tentarLogin = (email: string, senha: string) => responderMock('/auth/login', { method: 'POST', body: JSON.stringify({ email, senha }) });
const login = async (nome: string) => (await (await tentarLogin(`${nome}@petvetfarma.dev`, SENHA_DEMO)).json()).token as string;
const ANA = 1;
const CARLOS = 2;

describe('servidor mock: privacidade e senha da Fase 7 iguais à API', () => {
  let ana: string;
  let bruno: string;
  let paula: string;
  let dono: string;

  beforeEach(async () => {
    localStorage.clear();
    reiniciarMock();
    [ana, bruno, paula, dono] = await Promise.all(['ana', 'bruno', 'paula', 'dono'].map(login));
  });

  it('o cliente exclui a própria conta: sai na hora, some do cadastro e o prontuário continua com a veterinária', async () => {
    expect((await chamar('POST', `/clientes/${ANA}/anonimizacao`, ana, { senha: SENHA_DEMO })).status).toBe(204);

    expect((await chamar('GET', '/auth/eu', ana)).status).toBe(401);
    expect((await tentarLogin('ana@petvetfarma.dev', SENHA_DEMO)).status).toBe(401);
    expect((await chamar('GET', `/clientes/${ANA}`, dono)).status).toBe(404);
    expect(await ler('/clientes?busca=removido', dono)).toEqual([]);
    const [thor] = await ler('/clinica/pets?busca=thor', paula);
    expect(thor).toMatchObject({ nome: 'Thor', ativo: false, tutor: 'Cadastro removido', tutorTelefone: null });
    expect((await chamar('GET', `/pets/${thor.id}/ficha`, paula)).status).toBe(200);
    expect((await chamar('POST', `/pets/${thor.id}/atendimentos`, paula, { tipo: 'CONSULTA' })).status).toBe(422);
  });

  it('só o próprio cliente ou o dono, e com a senha certa', async () => {
    expect((await chamar('POST', `/clientes/${CARLOS}/anonimizacao`, ana, { senha: SENHA_DEMO })).status).toBe(403);
    expect((await chamar('POST', `/clientes/${CARLOS}/anonimizacao`, bruno, { senha: SENHA_DEMO })).status).toBe(403);
    const errada = await chamar('POST', `/clientes/${CARLOS}/anonimizacao`, dono, { senha: 'errada' });
    expect(errada.status).toBe(422);
    expect(await mensagemDe(errada)).toBe('senha incorreta');
    expect((await chamar('POST', `/clientes/${CARLOS}/anonimizacao`, dono, { senha: SENHA_DEMO })).status).toBe(204);
  });

  it('atendimento em rascunho não impede: guarda o nome do tutor e a veterinária ainda assina', async () => {
    const [pipoca] = await ler('/clinica/pets?busca=pipoca', paula);
    const rascunho = await (await chamar('POST', `/pets/${pipoca.id}/atendimentos`, paula, { tipo: 'CONSULTA' })).json();
    expect((await chamar('POST', `/clientes/${CARLOS}/anonimizacao`, dono, { senha: SENHA_DEMO })).status).toBe(204);
    expect((await ler(`/atendimentos/${rascunho.id}`, paula)).versao).toBe(rascunho.versao + 1);
  });

  it('a prévia mostra o crédito que se perde, e a declaração de quem saiu é só da veterinária', async () => {
    expect(await ler(`/clientes/${ANA}/anonimizacao`, dono)).toEqual({ creditoPerdido: 0 });
    await chamar('POST', `/clientes/${ANA}/anonimizacao`, dono, { senha: SENHA_DEMO });
    const [thor] = await ler('/clinica/pets?busca=thor', paula);
    const { atendimentos } = await ler(`/pets/${thor.id}/ficha`, paula);
    expect((await chamar('GET', `/atendimentos/${atendimentos[0].id}/declaracao`, bruno)).status).toBe(403);
    expect((await chamar('GET', `/atendimentos/${atendimentos[0].id}/declaracao`, paula)).status).toBe(200);
  });

  it('trocar a senha invalida o token antigo e devolve um novo', async () => {
    const trocar = (senhaAtual: string, novaSenha: string) => chamar('PUT', '/auth/senha', bruno, { senhaAtual, novaSenha });
    expect((await trocar(SENHA_DEMO, 'curta')).status).toBe(400);
    expect((await trocar('errada', 'outra-senha-1')).status).toBe(422);
    expect(await mensagemDe(await trocar(SENHA_DEMO, SENHA_DEMO))).toBe('a nova senha precisa ser diferente da atual');

    const r = await trocar(SENHA_DEMO, 'outra-senha-1');
    expect(r.status).toBe(200);
    expect((await chamar('GET', '/auth/eu', bruno)).status).toBe(401);
    expect((await chamar('GET', '/auth/eu', (await r.json()).token)).status).toBe(200);
  });
});
