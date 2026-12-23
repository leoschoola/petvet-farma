import type { Vacina } from '../../api/tipos';
import { formatarData } from '../../utils/formatacao';

const hoje = () => new Date().toLocaleDateString('sv-SE');

interface Props {
  vacinas: Vacina[];
  /** Só a veterinária anula um registro errado. */
  onAnular?: (v: Vacina) => void;
}

export default function ListaVacinas({ vacinas, onAnular }: Props) {
  if (vacinas.length === 0) return <p className="pagina__sub">Nenhuma vacina registrada.</p>;
  return (
    <ul className="lista" aria-label="Vacinas">
      {vacinas.map((v) => (
        <li key={v.id} className="lista__item">
          <div>
            <strong>{v.nome}</strong>
            <small>
              Aplicada em {formatarData(v.aplicadaEm)}{v.lote ? ` · lote ${v.lote}` : ''}{v.naLoja ? '' : ' · em outro lugar'}
            </small>
            {v.motivoAnulacao && <small>Anulada: {v.motivoAnulacao}</small>}
          </div>
          {v.motivoAnulacao && <span className="selo selo--off">Anulada</span>}
          {v.proximaDose && v.vigente && (
            <span className={v.proximaDose < hoje() ? 'selo selo--off' : 'selo'}>
              {v.proximaDose < hoje() ? 'Atrasada desde' : 'Próxima em'} {formatarData(v.proximaDose)}
            </span>
          )}
          {onAnular && !v.motivoAnulacao && (
            <button type="button" className="botao botao--texto" aria-label={`Anular ${v.nome} de ${formatarData(v.aplicadaEm)}`}
              onClick={() => onAnular(v)}>Anular</button>
          )}
        </li>
      ))}
    </ul>
  );
}
