import type { Vacina } from '../../api/tipos';
import { formatarData } from '../../utils/formatacao';

const hoje = () => new Date().toLocaleDateString('sv-SE');

export default function ListaVacinas({ vacinas }: { vacinas: Vacina[] }) {
  if (vacinas.length === 0) return <p className="pagina__sub">Nenhuma vacina registrada.</p>;
  // A lista vem da mais nova para a mais velha: só a primeira de cada tipo tem lembrete valendo.
  const vigente = (v: Vacina) => vacinas.find((x) => x.tipo === v.tipo)?.id === v.id;
  return (
    <ul className="lista" aria-label="Vacinas">
      {vacinas.map((v) => (
        <li key={v.id} className="lista__item">
          <div>
            <strong>{v.nome}</strong>
            <small>
              Aplicada em {formatarData(v.aplicadaEm)}{v.lote ? ` · lote ${v.lote}` : ''}{v.naLoja ? '' : ' · em outro lugar'}
            </small>
          </div>
          {v.proximaDose && vigente(v) && (
            <span className={v.proximaDose < hoje() ? 'selo selo--off' : 'selo'}>
              {v.proximaDose < hoje() ? 'Atrasada desde' : 'Próxima em'} {formatarData(v.proximaDose)}
            </span>
          )}
        </li>
      ))}
    </ul>
  );
}
