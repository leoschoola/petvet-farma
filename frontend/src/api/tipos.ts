/** Espelho dos DTOs do back-end (pacote dto/). Mudou lá, muda aqui e no mock. */

export type Perfil = 'DONO' | 'FUNCIONARIO' | 'VETERINARIO' | 'CLIENTE';
export type Especie = 'CAO' | 'GATO';
export type Sexo = 'MACHO' | 'FEMEA';

export interface Usuario {
  id: number;
  nome: string;
  email: string;
  perfil: Perfil;
  crmv: string | null;
  ativo: boolean;
  clienteId: number | null;
}

export interface LoginResposta {
  token: string;
  usuario: Usuario;
}

export interface Endereco {
  cep: string;
  logradouro: string;
  numero: string;
  complemento?: string | null;
  bairro: string;
  cidade: string;
  uf: string;
}

export interface Cliente {
  id: number;
  nome: string;
  cpf: string;
  telefone: string;
  email: string | null;
  endereco: Endereco;
  consentimentoWhatsapp: boolean;
  consentimentoEm: string | null;
  temConta: boolean;
}

export interface ClienteResumo {
  id: number;
  nome: string;
  cpf: string;
  telefone: string;
}

export interface Raca {
  id: number;
  especie: Especie;
  nome: string;
}

export interface Pet {
  id: number;
  clienteId: number;
  nome: string;
  especie: Especie;
  raca: Raca;
  sexo: Sexo;
  dataNascimento: string;
  castrado: boolean;
}

export interface PetPedido {
  nome: string;
  racaId: number;
  sexo: Sexo;
  dataNascimento: string;
  castrado: boolean;
}

export interface ClientePedido {
  nome: string;
  telefone: string;
  email?: string;
  endereco: Endereco;
  consentimentoWhatsapp: boolean;
}

export const NOME_PERFIL: Record<Perfil, string> = {
  DONO: 'Dono',
  FUNCIONARIO: 'Funcionário',
  VETERINARIO: 'Veterinária',
  CLIENTE: 'Cliente',
};
