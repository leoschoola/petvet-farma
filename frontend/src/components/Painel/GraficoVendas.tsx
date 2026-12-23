import { useState } from 'react';
import type { DiaDeVenda } from '../../api/tipos';
import { formatarData, formatarMoeda } from '../../utils/formatacao';
import { agruparDias, type Barra } from '../../utils/painel';

const periodo = (b: Barra) => (b.de === b.ate ? formatarData(b.de) : `${formatarData(b.de)} a ${formatarData(b.ate)}`);
const curto = (iso: string) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;

/** Faturamento por dia. Passar o mouse ou tocar numa barra mostra o valor; a tabela traz os mesmos números. */
export default function GraficoVendas({ dias }: { dias: DiaDeVenda[] }) {
  const [escolhida, setEscolhida] = useState<string | null>(null);
  const barras = agruparDias(dias);
  const maior = barras.reduce((m, b) => (b.total > m.total ? b : m), barras[0]);
  const ativa = barras.find((b) => b.de === escolhida) ?? maior;

  return (
    <figure className="grafico">
      <figcaption>
        <strong>{formatarMoeda(ativa.total)}</strong>{' '}
        <span>{periodo(ativa)}{ativa === maior && ' (o maior do período)'}</span>
      </figcaption>
      <div className="grafico__area" aria-hidden="true" 
        // No toque, o navegador dispara "leave" ao levantar o dedo: a barra tocada precisa continuar escolhida.
        onPointerLeave={(e) => e.pointerType === 'mouse' && setEscolhida(null)}>
        {barras.map((b) => (
          <div key={b.de} className={`grafico__coluna${b === ativa ? ' grafico__coluna--ativa' : ''}`}
            onPointerEnter={() => setEscolhida(b.de)} onPointerDown={() => setEscolhida(b.de)}>
            <span style={{ height: `${maior.total > 0 ? (b.total / maior.total) * 100 : 0}%` }} />
          </div>
        ))}
      </div>
      <div className="grafico__eixo" aria-hidden="true">
        <span>{curto(barras[0].de)}</span><span>{curto(barras[barras.length - 1].ate)}</span>
      </div>
      <details>
        <summary>Ver os números</summary>
        <table className="tabela" aria-label="Faturamento por dia">
          <thead><tr><th>Período</th><th>Faturamento</th></tr></thead>
          <tbody>{barras.map((b) => <tr key={b.de}><td>{periodo(b)}</td><td>{formatarMoeda(b.total)}</td></tr>)}</tbody>
        </table>
      </details>
    </figure>
  );
}
