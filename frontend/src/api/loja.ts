import { requisicao } from './config';

/** Espelho de dto/LojaResponseDTO.java. */
export interface Loja {
  nome: string;
  endereco: {
    logradouro: string;
    numero: string;
    bairro: string;
    cidade: string;
    uf: string;
    cep: string;
    latitude: number;
    longitude: number;
  };
  telefone: string;
  whatsapp: string;
  horarioFuncionamento: string;
  links: {
    mapa: string;
    whatsapp: string;
    instagram: string;
  };
}

export function buscarLoja(): Promise<Loja> {
  return requisicao<Loja>('/loja');
}
