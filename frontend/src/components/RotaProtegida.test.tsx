import { render, screen } from '@testing-library/react';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import type { Usuario } from '../api/tipos';
import * as auth from '../context/AuthContext';
import RotaProtegida from './RotaProtegida';

function simularUsuario(usuario: Partial<Usuario> | null) {
  vi.spyOn(auth, 'useAuth').mockReturnValue({
    usuario: usuario as Usuario | null,
    carregando: false,
    entrar: vi.fn(),
    cadastrar: vi.fn(),
    trocarSenha: vi.fn(),
    sair: vi.fn(),
    saiuPorVontade: false,
  });
}

function abrir(caminho: string) {
  render(
    <MemoryRouter initialEntries={[caminho]}>
      <Routes>
        <Route path="/" element={<p>início</p>} />
        <Route path="/entrar" element={<p>tela de login</p>} />
        <Route path="/equipe" element={<RotaProtegida perfis={['DONO']}><p>tela da equipe</p></RotaProtegida>} />
      </Routes>
    </MemoryRouter>,
  );
}

describe('RotaProtegida', () => {
  afterEach(() => vi.restoreAllMocks());

  it('manda para o login quem não entrou', () => {
    simularUsuario(null);
    abrir('/equipe');
    expect(screen.getByText('tela de login')).toBeInTheDocument();
  });

  it('manda para o início quem entrou com o perfil errado', () => {
    simularUsuario({ id: 2, perfil: 'FUNCIONARIO' });
    abrir('/equipe');
    expect(screen.getByText('início')).toBeInTheDocument();
  });

  it('mostra a tela para o perfil certo', () => {
    simularUsuario({ id: 1, perfil: 'DONO' });
    abrir('/equipe');
    expect(screen.getByText('tela da equipe')).toBeInTheDocument();
  });
});
