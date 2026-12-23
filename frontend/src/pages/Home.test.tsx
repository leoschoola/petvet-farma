import { render, screen } from '@testing-library/react';
import { MemoryRouter } from 'react-router-dom';
import Home from './Home';
import * as lojaApi from '../api/loja';
import { ErroApi } from '../api/config';
import { LOJA } from '../api/mock/dados';

function renderizar() {
  return render(
    <MemoryRouter>
      <Home />
    </MemoryRouter>,
  );
}

describe('Home', () => {
  afterEach(() => vi.restoreAllMocks());

  it('mostra endereço, horário e links da loja vindos da API', async () => {
    vi.spyOn(lojaApi, 'buscarLoja').mockResolvedValue(LOJA);
    renderizar();

    expect(await screen.findByText(/Rua José Barros Magaldi, 15/)).toBeInTheDocument();
    expect(screen.getByText('Segunda a sábado, das 9h às 19h')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: '(11) 5851-0836' })).toHaveAttribute('href', 'tel:+551158510836');
    expect(screen.getByRole('link', { name: 'WhatsApp' })).toHaveAttribute('href', 'https://wa.me/551158510836');
    expect(screen.getByRole('link', { name: 'Instagram' })).toHaveAttribute(
      'href',
      'https://www.instagram.com/petvetfarma/',
    );
  });

  it('mostra a mensagem de erro quando a API falha', async () => {
    vi.spyOn(lojaApi, 'buscarLoja').mockRejectedValue(new ErroApi(0, 'não foi possível conectar'));
    renderizar();

    expect(await screen.findByRole('alert')).toHaveTextContent('Não foi possível conectar');
  });

  it('lista só serviços que a loja oferece (sem banho e tosa)', () => {
    vi.spyOn(lojaApi, 'buscarLoja').mockResolvedValue(LOJA);
    renderizar();

    expect(screen.getByText('Consulta veterinária')).toBeInTheDocument();
    expect(screen.queryByText(/banho|tosa/i)).not.toBeInTheDocument();
  });
});
