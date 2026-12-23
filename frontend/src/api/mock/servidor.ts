/**
 * Servidor mock da demo pública. Implementa as MESMAS rotas, status e mensagens da API Spring.
 * Toda mudança de contrato na API deve ser replicada aqui (regra do CLAUDE.md).
 */
import { LOJA } from './dados';

function json(status: number, corpo: unknown): Response {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { 'Content-Type': 'application/json' },
  });
}

function erro(status: number, mensagem: string, caminho: string): Response {
  return json(status, { timestamp: new Date().toISOString(), status, mensagem, caminho });
}

export async function responderMock(endpoint: string, init: RequestInit = {}): Promise<Response> {
  const metodo = (init.method ?? 'GET').toUpperCase();
  const caminho = endpoint.split('?')[0];

  if (caminho === '/loja' && metodo === 'GET') return json(200, LOJA);

  // Igual à API: tudo que não é rota pública exige login, e o login só chega na fase 1.
  return erro(401, 'autenticação necessária', caminho);
}
