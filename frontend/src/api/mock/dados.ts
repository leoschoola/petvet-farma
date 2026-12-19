import type { Loja } from '../loja';

/** Mesmos dados da migração V1__loja.sql, já no formato do LojaResponseDTO. */
export const LOJA: Loja = {
  nome: 'PetVet Farma',
  endereco: {
    logradouro: 'Rua José Barros Magaldi',
    numero: '15',
    bairro: 'Jardim São João',
    cidade: 'São Paulo',
    uf: 'SP',
    cep: '05815000',
    latitude: -23.661,
    longitude: -46.772,
  },
  telefone: '1158510836',
  whatsapp: '551158510836',
  horarioFuncionamento: 'Segunda a sábado, das 9h às 19h',
  links: {
    mapa:
      'https://www.google.com/maps/search/?api=1&query=Rua+Jos%C3%A9+Barros+Magaldi%2C+15+-+Jardim+S%C3%A3o+Jo%C3%A3o%2C+S%C3%A3o+Paulo+-+SP%2C+05815000',
    whatsapp: 'https://wa.me/551158510836',
    instagram: 'https://www.instagram.com/petvetfarma/',
  },
};
