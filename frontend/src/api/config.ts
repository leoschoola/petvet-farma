/**
 * Ponto único de saída para a API.
 * - Monta a URL a partir de VITE_API_URL.
 * - Em modo demonstração (VITE_USE_MOCK=true) responde com o servidor mock, no mesmo
 *   formato da API Spring: as páginas não sabem a diferença.
 * - Converte erros no ErrorResponse do back-end ({ status, mensagem, ... }) em ErroApi.
 */
import { responderMock } from './mock/servidor';

export const API_BASE_URL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

/** true quando o site roda com dados de demonstração, sem back-end. */
export const USAR_MOCK = import.meta.env.VITE_USE_MOCK === 'true';

/** Formato de erro da API (dto/ErrorResponse.java). */
export interface ErrorResponse {
  timestamp: string;
  status: number;
  mensagem: string;
  caminho: string;
}

/** Erro de API com a mensagem enviada pelo back-end. */
export class ErroApi extends Error {
  readonly status: number;

  constructor(status: number, mensagem: string) {
    super(mensagem);
    this.name = 'ErroApi';
    this.status = status;
  }
}

const CHAVE_TOKEN = 'petvet_token';

/** O token fica no localStorage: sobrevive a recarregar a página, some no "Sair". */
export function lerToken(): string | null {
  try {
    return localStorage.getItem(CHAVE_TOKEN);
  } catch {
    return null;
  }
}

export function guardarToken(token: string | null): void {
  try {
    if (token) localStorage.setItem(CHAVE_TOKEN, token);
    else localStorage.removeItem(CHAVE_TOKEN);
  } catch {
    // navegador sem localStorage (modo privado antigo): segue sem lembrar o login
  }
}

/** O AuthContext registra aqui o que fazer quando a API recusa o token (expirou ou conta desativada). */
let aoSessaoExpirar: (() => void) | null = null;
export function registrarSessaoExpirada(fn: (() => void) | null): void {
  aoSessaoExpirar = fn;
}

export async function apiCall(endpoint: string, options: RequestInit = {}): Promise<Response> {
  const headers = new Headers(options.headers);
  // FormData (upload) fica sem Content-Type: o navegador põe "multipart/form-data; boundary=...".
  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  const token = lerToken();
  if (token) headers.set('Authorization', `Bearer ${token}`);

  const init = { ...options, headers };
  const resposta = USAR_MOCK ? await responderMock(endpoint, init) : await fetch(`${API_BASE_URL}${endpoint}`, init);

  // Só se o token recusado ainda for o atual: ao trocar a senha, uma chamada que saiu antes volta com 401 atrasado.
  if (resposta.status === 401 && token && token === lerToken() && aoSessaoExpirar) aoSessaoExpirar();
  return resposta;
}

/** Faz a chamada e, em erro, lança ErroApi com a mensagem do back-end. */
async function chamar(endpoint: string, options?: RequestInit): Promise<Response> {
  let resposta: Response;
  try {
    resposta = await apiCall(endpoint, options);
  } catch {
    throw new ErroApi(0, 'Não foi possível conectar ao servidor. Tente novamente em instantes.');
  }

  if (!resposta.ok) {
    let mensagem = `Erro ${resposta.status}`;
    try {
      const corpo = (await resposta.json()) as Partial<ErrorResponse>;
      if (corpo?.mensagem) mensagem = corpo.mensagem;
    } catch {
      // corpo vazio ou não-JSON: mantém a mensagem genérica
    }
    throw new ErroApi(resposta.status, mensagem);
  }
  return resposta;
}

/** Baixa um arquivo da API (ex.: PDF). Vai com o token, por isso não dá para usar um link comum. */
export async function baixar(endpoint: string, nomeArquivo: string): Promise<void> {
  const url = URL.createObjectURL(await (await chamar(endpoint)).blob());
  const link = document.createElement('a');
  link.href = url;
  link.download = nomeArquivo;
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 10_000);
}

/** Faz a chamada e devolve o JSON já tipado. */
export async function requisicao<T>(endpoint: string, options?: RequestInit): Promise<T> {
  const resposta = await chamar(endpoint, options);
  if (resposta.status === 204) return undefined as T;
  return (await resposta.json()) as T;
}

/** Mensagem amigável para mostrar na tela a partir de qualquer erro. */
export function mensagemDeErro(erro: unknown, padrao = 'Algo deu errado. Tente novamente.'): string {
  if (erro instanceof ErroApi) {
    return erro.message.charAt(0).toUpperCase() + erro.message.slice(1);
  }
  return padrao;
}
