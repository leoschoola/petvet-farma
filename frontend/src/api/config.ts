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

export async function apiCall(endpoint: string, options: RequestInit = {}): Promise<Response> {
  const headers = new Headers(options.headers);
  if (options.body && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  const init = { ...options, headers };
  return USAR_MOCK ? responderMock(endpoint, init) : fetch(`${API_BASE_URL}${endpoint}`, init);
}

/** Faz a chamada e devolve o JSON já tipado. Em erro, lança ErroApi com a mensagem do back-end. */
export async function requisicao<T>(endpoint: string, options?: RequestInit): Promise<T> {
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
