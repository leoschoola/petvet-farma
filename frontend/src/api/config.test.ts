import { ErroApi, mensagemDeErro, requisicao } from './config';

describe('requisicao', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('devolve o JSON quando a resposta é 2xx', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ ok: 1 }), { status: 200 })));
    await expect(requisicao<{ ok: number }>('/x')).resolves.toEqual({ ok: 1 });
  });

  it('lança ErroApi com a mensagem do back-end', async () => {
    const corpo = { status: 422, mensagem: 'estoque insuficiente', caminho: '/x', timestamp: '' };
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify(corpo), { status: 422 })));
    await expect(requisicao('/x')).rejects.toMatchObject({ status: 422, message: 'estoque insuficiente' });
  });

  it('lança ErroApi de conexão quando o servidor não responde', async () => {
    vi.stubGlobal('fetch', vi.fn().mockRejectedValue(new TypeError('Failed to fetch')));
    await expect(requisicao('/x')).rejects.toMatchObject({ status: 0 });
  });
});

describe('mensagemDeErro', () => {
  it('capitaliza a mensagem do back-end', () => {
    expect(mensagemDeErro(new ErroApi(409, 'cpf já cadastrado'))).toBe('Cpf já cadastrado');
  });

  it('usa a mensagem padrão para erros desconhecidos', () => {
    expect(mensagemDeErro(new Error('x'))).toBe('Algo deu errado. Tente novamente.');
  });
});
