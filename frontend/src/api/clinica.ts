import { baixar, requisicao } from './config';
import type {
  Atendimento, AtendimentoPedido, AtendimentoResumo, ExameDono, ExameTipo, FichaClinica, FichaClinicaPedido, FichaPet,
  MargemExames, Parceiro, PetClinica, ReceitaBalcao, StatusExame, Termo, TermoPedido, TipoAtendimento, TipoTermo, Vacina,
  VacinaPedido, VacinaProxima,
} from './tipos';

const json = (method: string, corpo: unknown): RequestInit => ({ method, body: JSON.stringify(corpo) });

// Veterinária
export const buscarPacientes = (busca: string): Promise<PetClinica[]> => requisicao(`/clinica/pets?busca=${encodeURIComponent(busca)}`);
export const buscarFicha = (petId: number): Promise<FichaPet> => requisicao(`/pets/${petId}/ficha`);
export const salvarFicha = (petId: number, pedido: FichaClinicaPedido): Promise<FichaClinica> =>
  requisicao(`/pets/${petId}/ficha-clinica`, json('PUT', pedido));
export const abrirAtendimento = (petId: number, tipo: TipoAtendimento): Promise<Atendimento> =>
  requisicao(`/pets/${petId}/atendimentos`, json('POST', { tipo }));
export const meusRascunhos = (): Promise<AtendimentoResumo[]> => requisicao('/atendimentos/rascunhos');
export const buscarAtendimento = (id: number): Promise<Atendimento> => requisicao(`/atendimentos/${id}`);
export const salvarAtendimento = (id: number, pedido: AtendimentoPedido): Promise<Atendimento> =>
  requisicao(`/atendimentos/${id}`, json('PUT', pedido));
export const assinarAtendimento = (id: number, versao: number): Promise<Atendimento> =>
  requisicao(`/atendimentos/${id}/assinar`, json('POST', { versao }));
export const registrarAdendo = (id: number, texto: string): Promise<Atendimento> =>
  requisicao(`/atendimentos/${id}/adendos`, json('POST', { texto }));
export const registrarVacina = (petId: number, pedido: VacinaPedido): Promise<Vacina> =>
  requisicao(`/pets/${petId}/vacinas`, json('POST', pedido));
export const anularVacina = (vacinaId: number, motivo: string): Promise<Vacina> =>
  requisicao(`/vacinas/${vacinaId}/anular`, json('POST', { motivo }));
export const registrarTermo = (petId: number, pedido: TermoPedido): Promise<Termo> =>
  requisicao(`/pets/${petId}/termos`, json('POST', pedido));

// Tutor e equipe
export const carteiraDeVacinas = (petId: number): Promise<Vacina[]> => requisicao(`/pets/${petId}/vacinas`);
export const vacinasProximas = (dias = 30): Promise<VacinaProxima[]> => requisicao(`/vacinas/proximas?dias=${dias}`);
export const prontuarioDoPet = (petId: number): Promise<AtendimentoResumo[]> => requisicao(`/pets/${petId}/prontuario`);
export const receitasDoCliente = (clienteId: number): Promise<ReceitaBalcao[]> => requisicao(`/clientes/${clienteId}/receitas`);

// Exames terceirizados
export const tiposDeExame = (): Promise<ExameTipo[]> => requisicao('/exames/tipos');
export const listarParceiros = (): Promise<Parceiro[]> => requisicao('/parceiros');
export const cadastrarParceiro = (nome: string, telefone: string): Promise<Parceiro> =>
  requisicao('/parceiros', json('POST', { nome, telefone }));
export const listarExames = (status: StatusExame): Promise<ExameDono[]> => requisicao(`/exames?status=${status}`);
export const conferirExame = (id: number, parceiroId: number, custo: number): Promise<ExameDono> =>
  requisicao(`/exames/${id}/conferir`, json('POST', { parceiroId, custo }));
export const margemDeExames = (de: string, ate: string): Promise<MargemExames> => requisicao(`/exames/margem?de=${de}&ate=${ate}`);

// Documentos (PDF gerado no back-end)
export const baixarProntuario = (id: number) => baixar(`/atendimentos/${id}/pdf`, `prontuario-${id}.pdf`);
export const baixarDeclaracao = (id: number) => baixar(`/atendimentos/${id}/declaracao`, `declaracao-${id}.pdf`);
export const baixarTermo = (id: number) => baixar(`/termos/${id}/pdf`, `termo-${id}.pdf`);
export const baixarTermoEmBranco = (petId: number, tipo: TipoTermo, procedimento: string) =>
  baixar(`/termos/modelo?${new URLSearchParams({ petId: String(petId), tipo, procedimento })}`, 'termo-em-branco.pdf');
