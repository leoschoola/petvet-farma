import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { mensagemDeErro } from '../api/config';
import { apagarArea, listarAreas, salvarArea } from '../api/retencao';
import type { AreaEntrega as Area } from '../api/tipos';

/** Dono: começos de CEP que a loja atende. */
export default function AreaEntrega() {
  const [areas, setAreas] = useState<Area[]>([]);
  const [cep, setCep] = useState('');
  const [regiao, setRegiao] = useState('');
  const [erro, setErro] = useState('');

  const carregar = useCallback(() => {
    listarAreas().then(setAreas).catch((e) => setErro(mensagemDeErro(e)));
  }, []);
  useEffect(carregar, [carregar]);

  async function agir(acao: () => Promise<unknown>, depois?: () => void) {
    setErro('');
    try {
      await acao();
      depois?.();
      carregar();
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  function enviar(e: FormEvent) {
    e.preventDefault();
    if (cep.length !== 5) return setErro('Informe os 5 primeiros números do CEP.');
    void agir(() => salvarArea(cep, regiao.trim()), () => {
      setCep('');
      setRegiao('');
    });
  }

  return (
    <section className="container pagina">
      <h1>Onde a loja entrega</h1>
      <p className="pagina__sub">Pelo começo do CEP. Mudar aqui vale para os próximos pedidos; os que já foram feitos continuam.</p>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <form className="form" onSubmit={enviar} aria-label="Nova área">
        <div className="linha-campos">
          <div className="campo">
            <label htmlFor="a-cep">Começo do CEP</label>
            <input id="a-cep" inputMode="numeric" value={cep} onChange={(e) => setCep(e.target.value.replace(/\D/g, '').slice(0, 5))} placeholder="05815" required />
          </div>
          <div className="campo">
            <label htmlFor="a-regiao">Região</label>
            <input id="a-regiao" value={regiao} onChange={(e) => setRegiao(e.target.value)} maxLength={80} required />
          </div>
        </div>
        <button type="submit" className="botao" style={{ justifySelf: 'start' }}>Salvar área</button>
      </form>
      <ul className="lista" style={{ marginTop: 20, maxWidth: 560 }} aria-label="Áreas de entrega">
        {areas.map((a) => (
          <li key={a.cepPrefixo} className="lista__item">
            <div><strong>{a.cepPrefixo}</strong><small>{a.regiao}</small></div>
            <button type="button" className="botao botao--texto" onClick={() => agir(() => apagarArea(a.cepPrefixo))}
              aria-label={`Parar de entregar no CEP ${a.cepPrefixo}`}>
              Remover
            </button>
          </li>
        ))}
      </ul>
    </section>
  );
}
