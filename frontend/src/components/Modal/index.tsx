import { useEffect, useRef, type ReactNode } from 'react';
import './Modal.css';

interface Props {
  titulo: string;
  aberto: boolean;
  onFechar: () => void;
  children: ReactNode;
}

/** Usa o <dialog> nativo: foco preso dentro, Esc fecha, leitor de tela entende sozinho. */
export default function Modal({ titulo, aberto, onFechar, children }: Props) {
  const ref = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialogo = ref.current;
    if (!dialogo) return;
    if (aberto && !dialogo.open) {
      // Ambientes sem showModal (ex.: jsdom dos testes) abrem pelo atributo.
      if (typeof dialogo.showModal === 'function') dialogo.showModal();
      else dialogo.setAttribute('open', '');
    }
    if (!aberto && dialogo.open) {
      if (typeof dialogo.close === 'function') dialogo.close();
      else dialogo.removeAttribute('open');
    }
  }, [aberto]);

  return (
    // O evento "close" chega atrasado, também quando fomos nós que fechamos. Só o Esc (ainda aberto) avisa o pai:
    // senão onFechar rodaria duas vezes e apagaria o que a pessoa já começou a digitar na tela de trás.
    <dialog ref={ref} className="modal" aria-label={titulo} onClose={() => aberto && onFechar()}>
      <div className="modal__topo">
        <h2>{titulo}</h2>
        <button type="button" className="botao botao--texto" onClick={onFechar}>
          Fechar
        </button>
      </div>
      {aberto && children}
    </dialog>
  );
}
