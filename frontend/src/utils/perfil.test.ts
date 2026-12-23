import { inicioDoPerfil } from './perfil';

describe('inicioDoPerfil', () => {
  it('manda cada perfil para a sua tela inicial', () => {
    expect(inicioDoPerfil({ perfil: 'CLIENTE' })).toBe('/meus-pets');
    expect(inicioDoPerfil({ perfil: 'DONO' })).toBe('/equipe');
    expect(inicioDoPerfil({ perfil: 'FUNCIONARIO' })).toBe('/clientes');
    expect(inicioDoPerfil({ perfil: 'VETERINARIO' })).toBe('/clientes');
  });
});
