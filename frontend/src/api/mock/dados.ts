import type { Loja } from '../loja';
import type { Especie, Raca } from '../tipos';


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

/** Mesma lista e mesma ordem de ids da V2__usuarios_clientes_pets.sql. */
const NOMES_CAES = [
  'SRD (sem raça definida)', 'Beagle', 'Border Collie', 'Boxer', 'Buldogue Francês', 'Buldogue Inglês', 'Chihuahua',
  'Cocker Spaniel', 'Dachshund', 'Dálmata', 'Golden Retriever', 'Husky Siberiano', 'Labrador Retriever', 'Lhasa Apso',
  'Maltês', 'Pastor Alemão', 'Pinscher', 'Pit Bull', 'Poodle', 'Pug', 'Rottweiler', 'Schnauzer', 'Shih Tzu',
  'Spitz Alemão', 'Yorkshire Terrier',
];
const NOMES_GATOS = [
  'SRD (sem raça definida)', 'Angorá', 'Bengal', 'British Shorthair', 'Exótico', 'Maine Coon', 'Persa', 'Ragdoll',
  'Siamês', 'Sphynx',
];

export const RACAS: Raca[] = [
  ...NOMES_CAES.map((nome, i) => ({ id: i + 1, especie: 'CAO' as Especie, nome })),
  ...NOMES_GATOS.map((nome, i) => ({ id: NOMES_CAES.length + i + 1, especie: 'GATO' as Especie, nome })),
];

/** Senha de todas as contas da demo. */
export const SENHA_DEMO = 'senha123';

export interface ContaDemo {
  email: string;
  nome: string;
  perfil: 'DONO' | 'FUNCIONARIO' | 'VETERINARIO' | 'CLIENTE';
  descricao: string;
}

/** As mesmas contas do db/demo/R__dados_demo.sql. */
export const CONTAS_DEMO: ContaDemo[] = [
  { email: 'ana@petvetfarma.dev', nome: 'Ana Souza', perfil: 'CLIENTE', descricao: 'Cliente · Ana Souza' },
  { email: 'bruno@petvetfarma.dev', nome: 'Bruno', perfil: 'FUNCIONARIO', descricao: 'Funcionário · Bruno' },
  { email: 'paula@petvetfarma.dev', nome: 'Dra. Paula Reis', perfil: 'VETERINARIO', descricao: 'Veterinária · Dra. Paula' },
  { email: 'dono@petvetfarma.dev', nome: 'Marcos (dono)', perfil: 'DONO', descricao: 'Dono · acesso total' },
];
