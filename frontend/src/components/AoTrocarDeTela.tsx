import { useEffect } from 'react';
import { useLocation } from 'react-router-dom';
import { tituloDaTela } from '../utils/titulo';

/** Numa SPA o navegador não faz isto sozinho: volta ao topo e troca o título da aba. */
export default function AoTrocarDeTela() {
  const { pathname } = useLocation();
  useEffect(() => {
    window.scrollTo(0, 0);
    document.title = tituloDaTela(pathname);
  }, [pathname]);
  return null;
}
