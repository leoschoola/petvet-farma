import { tituloDaTela } from './titulo';

it('usa o nome da tela, nunca o id que está no endereço', () => {
  expect(tituloDaTela('/')).toBe('PetVet Farma');
  expect(tituloDaTela('/clientes/3')).toBe('Clientes · PetVet Farma');
  expect(tituloDaTela('/nao-existe')).toBe('PetVet Farma');
});
