import { USAR_MOCK } from './config';

export interface EnderecoDoCep {
  logradouro: string;
  bairro: string;
  cidade: string;
  uf: string;
}

/** CEPs conhecidos da demo, para o modo mock funcionar sem internet. */
const CEPS_DEMO: Record<string, EnderecoDoCep> = {
  '05815000': { logradouro: 'Rua José Barros Magaldi', bairro: 'Jardim São João', cidade: 'São Paulo', uf: 'SP' },
  '01310100': { logradouro: 'Avenida Paulista', bairro: 'Bela Vista', cidade: 'São Paulo', uf: 'SP' },
};

/**
 * Preenche o endereço pelo CEP. O front chama o ViaCEP direto (serviço público e gratuito):
 * a API do PetVet não precisa ser intermediária de um dado que não é dela.
 * Devolve null se o CEP não existir ou o serviço estiver fora: a pessoa digita à mão.
 */
export async function buscarCep(cep: string): Promise<EnderecoDoCep | null> {
  const digitos = cep.replace(/\D/g, '');
  if (digitos.length !== 8) return null;
  if (USAR_MOCK) return CEPS_DEMO[digitos] ?? null;
  try {
    const resposta = await fetch(`https://viacep.com.br/ws/${digitos}/json/`);
    if (!resposta.ok) return null;
    const dados = await resposta.json();
    if (dados.erro) return null;
    return { logradouro: dados.logradouro, bairro: dados.bairro, cidade: dados.localidade, uf: dados.uf };
  } catch {
    return null;
  }
}
