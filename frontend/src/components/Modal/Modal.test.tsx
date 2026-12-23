import { fireEvent, render, screen } from '@testing-library/react';
import Modal from './index';

describe('Modal', () => {
  const montar = (aberto: boolean, onFechar: () => void) => <Modal titulo="Aviso" aberto={aberto} onFechar={onFechar}>texto</Modal>;

  it('Esc avisa o pai; o "close" atrasado de quem já fechou não avisa de novo', () => {
    const onFechar = vi.fn();
    const { rerender } = render(montar(true, onFechar));
    const dialogo = screen.getByRole('dialog', { name: 'Aviso' });
    fireEvent(dialogo, new Event('close'));
    expect(onFechar).toHaveBeenCalledTimes(1);

    rerender(montar(false, onFechar));
    fireEvent(dialogo, new Event('close'));
    expect(onFechar).toHaveBeenCalledTimes(1);
  });
});
