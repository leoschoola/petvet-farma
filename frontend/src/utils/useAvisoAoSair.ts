import { useEffect } from 'react';

const PERGUNTA = 'Há alterações que não foram salvas. Sair mesmo assim?';

/** Com alterações pendentes, pergunta antes de fechar a aba ou de seguir um link do site. */
export function useAvisoAoSair(pendente: boolean) {
  useEffect(() => {
    if (!pendente) return;
    const aoFechar = (e: BeforeUnloadEvent) => e.preventDefault();
    // Fase de captura: roda antes do clique chegar no <Link> do React Router.
    const aoClicar = (e: MouseEvent) => {
      const link = e.target instanceof Element ? e.target.closest('a[href]') : null;
      if (!link || link.getAttribute('target') === '_blank' || window.confirm(PERGUNTA)) return;
      e.preventDefault();
      e.stopPropagation();
    };
    window.addEventListener('beforeunload', aoFechar);
    document.addEventListener('click', aoClicar, true);
    return () => {
      window.removeEventListener('beforeunload', aoFechar);
      document.removeEventListener('click', aoClicar, true);
    };
  }, [pendente]);
}
