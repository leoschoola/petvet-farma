import { requisicao } from './config';
import type { AreaEntrega, ClienteSumido, Mensagem, Painel, StatusMensagem } from './tipos';

export const buscarPainel = (de: string, ate: string): Promise<Painel> => requisicao(`/painel?de=${de}&ate=${ate}`);

export const clientesSumidos = (dias: number): Promise<ClienteSumido[]> => requisicao(`/retencao/sumidos?dias=${dias}`);
export const convidarCliente = (clienteId: number): Promise<Mensagem> =>
  requisicao(`/retencao/sumidos/${clienteId}/mensagem`, { method: 'POST' });
export const listarMensagens = (status?: StatusMensagem): Promise<Mensagem[]> =>
  requisicao(`/retencao/mensagens${status ? `?status=${status}` : ''}`);
export const reenviarMensagem = (id: number): Promise<Mensagem> => requisicao(`/retencao/mensagens/${id}/reenviar`, { method: 'POST' });

export const listarAreas = (): Promise<AreaEntrega[]> => requisicao('/entrega/area');
export const salvarArea = (cepPrefixo: string, regiao: string): Promise<AreaEntrega> =>
  requisicao(`/entrega/area/${cepPrefixo}`, { method: 'PUT', body: JSON.stringify({ regiao }) });
export const apagarArea = (cepPrefixo: string): Promise<void> => requisicao(`/entrega/area/${cepPrefixo}`, { method: 'DELETE' });
