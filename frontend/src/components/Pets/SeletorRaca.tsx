import { useEffect, useMemo, useState } from 'react';
import { listarRacas } from '../../api/clientes';
import { mensagemDeErro } from '../../api/config';
import type { Especie, Raca } from '../../api/tipos';
import Modal from '../Modal';

interface Props {
  especie: Especie;
  selecionada: Raca | null;
  onEscolher: (raca: Raca) => void;
}

/** Raça escolhida num modal com busca (feedback do protótipo v2): a lista é longa demais para um select. */
export default function SeletorRaca({ especie, selecionada, onEscolher }: Props) {
  const [aberto, setAberto] = useState(false);
  const [racas, setRacas] = useState<Raca[]>([]);
  const [busca, setBusca] = useState('');
  const [erro, setErro] = useState('');

  useEffect(() => {
    let ativo = true;
    listarRacas(especie)
      .then((lista) => ativo && setRacas(lista))
      .catch((e) => ativo && setErro(mensagemDeErro(e)));
    return () => {
      ativo = false;
    };
  }, [especie]);

  // SRD primeiro: é a escolha mais comum no bairro.
  const filtradas = useMemo(() => {
    const termo = busca.trim().toLowerCase();
    return racas
      .filter((r) => r.nome.toLowerCase().includes(termo))
      .sort((a, b) => Number(b.nome.startsWith('SRD')) - Number(a.nome.startsWith('SRD')) || a.nome.localeCompare(b.nome));
  }, [racas, busca]);

  return (
    <div className="campo">
      <span id="rotulo-raca" style={{ fontSize: 13, fontWeight: 700 }}>Raça</span>
      <button type="button" className="botao botao--contorno" aria-labelledby="rotulo-raca botao-raca" id="botao-raca"
        onClick={() => setAberto(true)} style={{ justifyContent: 'space-between' }}>
        {selecionada?.nome ?? 'Escolher raça'}
      </button>
      <Modal titulo={especie === 'CAO' ? 'Raça do cão' : 'Raça do gato'} aberto={aberto} onFechar={() => setAberto(false)}>
        <div className="campo">
          <label htmlFor="busca-raca">Buscar raça</label>
          <input id="busca-raca" value={busca} onChange={(e) => setBusca(e.target.value)} autoFocus />
        </div>
        {erro && <p role="alert" className="alerta">{erro}</p>}
        <ul className="lista">
          {filtradas.map((raca) => (
            <li key={raca.id}>
              <button type="button" className="lista__item botao--texto" style={{ width: '100%', minHeight: 44, border: 0, background: 'none', cursor: 'pointer', textAlign: 'left' }}
                onClick={() => {
                  onEscolher(raca);
                  setAberto(false);
                  setBusca('');
                }}>
                {raca.nome}
              </button>
            </li>
          ))}
          {filtradas.length === 0 && racas.length > 0 && <li className="campo__dica">Nenhuma raça com esse nome.</li>}
        </ul>
      </Modal>
    </div>
  );
}
