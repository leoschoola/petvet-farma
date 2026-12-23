import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { cadastrarParceiro, conferirExame, listarExames, listarParceiros, margemDeExames } from '../api/clinica';
import { mensagemDeErro } from '../api/config';
import type { ExameDono, MargemExames, Parceiro } from '../api/tipos';
import { formatarDia, formatarMoeda, formatarTelefone, lerDecimal } from '../utils/formatacao';

const hoje = () => new Date().toLocaleDateString('sv-SE');
const inicioDoMes = () => `${hoje().slice(0, 8)}01`;

function Conferir({ exame, parceiros, onConferido }: { exame: ExameDono; parceiros: Parceiro[]; onConferido: () => void }) {
  const [parceiroId, setParceiroId] = useState(exame.parceiroIndicadoId);
  const [custo, setCusto] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const valor = lerDecimal(custo);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!Number.isFinite(valor) || valor < 0) return setErro('Informe quanto o parceiro cobrou.');
    setErro('');
    setEnviando(true);
    try {
      await conferirExame(exame.id, parceiroId, valor);
      onConferido();
    } catch (falha) {
      setErro(mensagemDeErro(falha));
      setEnviando(false);
    }
  }

  return (
    <li style={{ padding: '14px 0', borderBottom: '1px solid var(--cor-borda)' }}>
      <form className="form" onSubmit={enviar} aria-label={`Conferir ${exame.exame} de ${exame.pet}`}>
        <div>
          <strong>{exame.exame}: {exame.pet}</strong>
          <p className="campo__dica">{formatarDia(exame.data)} · cobrado do tutor {formatarMoeda(exame.valorCobrado)}</p>
        </div>
        <div className="linha-campos">
          <div className="campo">
            <label htmlFor={`parceiro-${exame.id}`}>Quem fez</label>
            <select id={`parceiro-${exame.id}`} value={parceiroId} onChange={(e) => setParceiroId(Number(e.target.value))}>
              {parceiros.map((p) => <option key={p.id} value={p.id}>{p.nome}</option>)}
            </select>
          </div>
          <div className="campo">
            <label htmlFor={`custo-${exame.id}`}>Custo (R$)</label>
            <input id={`custo-${exame.id}`} inputMode="decimal" value={custo} onChange={(e) => setCusto(e.target.value)} placeholder="0,00" />
          </div>
        </div>
        {Number.isFinite(valor) && <p className="campo__dica">Margem: {formatarMoeda(exame.valorCobrado - valor)}</p>}
        {erro && <p role="alert" className="alerta">{erro}</p>}
        <button type="submit" className="botao" style={{ justifySelf: 'start' }} disabled={enviando}>Conferir</button>
      </form>
    </li>
  );
}

/** Dono: confere quem fez cada exame e quanto custou. Só exame conferido entra na margem. */
export default function Exames() {
  const [pendentes, setPendentes] = useState<ExameDono[]>([]);
  const [parceiros, setParceiros] = useState<Parceiro[]>([]);
  const [margem, setMargem] = useState<MargemExames | null>(null);
  const [de, setDe] = useState(inicioDoMes());
  const [ate, setAte] = useState(hoje());
  const [nome, setNome] = useState('');
  const [telefone, setTelefone] = useState('');
  const [erro, setErro] = useState('');
  const [erroParceiro, setErroParceiro] = useState('');

  const carregar = useCallback(() => {
    Promise.all([listarExames('A_CONFERIR'), listarParceiros()])
      .then(([e, p]) => {
        setPendentes(e);
        setParceiros(p);
      })
      .catch((e) => setErro(mensagemDeErro(e)));
  }, []);
  const carregarMargem = useCallback(() => {
    if (!de || !ate) return;
    margemDeExames(de, ate).then((m) => {
      setMargem(m);
      setErro('');
    }).catch((e) => setErro(mensagemDeErro(e)));
  }, [de, ate]);
  useEffect(carregar, [carregar]);
  useEffect(carregarMargem, [carregarMargem]);

  async function novoParceiro(e: FormEvent) {
    e.preventDefault();
    setErroParceiro('');
    try {
      await cadastrarParceiro(nome.trim(), telefone.replace(/\D/g, ''));
      setNome('');
      setTelefone('');
      carregar();
    } catch (falha) {
      setErroParceiro(mensagemDeErro(falha));
    }
  }

  return (
    <section className="container pagina">
      <h1>Exames terceirizados</h1>
      {erro && <p role="alert" className="alerta">{erro}</p>}

      <div className="secao">
        <h2>A conferir</h2>
        {pendentes.length === 0 ? <p className="pagina__sub">Nada para conferir.</p> : (
          <ul className="lista" aria-label="Exames a conferir">
            {pendentes.map((e) => (
              <Conferir key={e.id} exame={e} parceiros={parceiros} onConferido={() => {
                carregar();
                carregarMargem();
              }} />
            ))}
          </ul>
        )}
      </div>

      <div className="secao">
        <h2>Margem no período</h2>
        <div className="linha-campos" style={{ maxWidth: 420 }}>
          <div className="campo">
            <label htmlFor="m-de">De</label>
            <input id="m-de" type="date" value={de} onChange={(e) => setDe(e.target.value)} />
          </div>
          <div className="campo">
            <label htmlFor="m-ate">Até</label>
            <input id="m-ate" type="date" value={ate} onChange={(e) => setAte(e.target.value)} />
          </div>
        </div>
        {margem && margem.quantidade === 0 && <p className="pagina__sub" style={{ marginTop: 12 }}>Nenhum exame conferido no período.</p>}
        {margem && margem.quantidade > 0 && (
          <div className="tabela-rolavel">
            <table className="tabela" aria-label="Margem por parceiro">
              <thead><tr><th>Parceiro</th><th>Exames</th><th>Cobrado</th><th>Custo</th><th>Margem</th></tr></thead>
              <tbody>
                {margem.porParceiro.map((p) => (
                  <tr key={p.parceiro}>
                    <td>{p.parceiro}</td><td>{p.quantidade}</td><td>{formatarMoeda(p.cobrado)}</td><td>{formatarMoeda(p.custo)}</td>
                    <td><strong>{formatarMoeda(p.margem)}</strong></td>
                  </tr>
                ))}
              </tbody>
              <tfoot>
                <tr>
                  <th>Total</th><th>{margem.quantidade}</th><th>{formatarMoeda(margem.cobrado)}</th><th>{formatarMoeda(margem.custo)}</th>
                  <th>{formatarMoeda(margem.margem)}</th>
                </tr>
              </tfoot>
            </table>
          </div>
        )}
      </div>

      <div className="secao">
        <h2>Parceiros</h2>
        <ul className="lista" aria-label="Parceiros">
          {parceiros.map((p) => (
            <li key={p.id} className="lista__item">
              <div><strong>{p.nome}</strong>{p.telefone && <small>{formatarTelefone(p.telefone)}</small>}</div>
            </li>
          ))}
        </ul>
        <form className="form" style={{ marginTop: 16 }} onSubmit={novoParceiro} aria-label="Novo parceiro">
          <div className="linha-campos">
            <div className="campo">
              <label htmlFor="p-nome">Nome do parceiro</label>
              <input id="p-nome" value={nome} onChange={(e) => setNome(e.target.value)} maxLength={120} required />
            </div>
            <div className="campo">
              <label htmlFor="p-telefone">Telefone (opcional)</label>
              <input id="p-telefone" inputMode="tel" value={telefone} onChange={(e) => setTelefone(e.target.value)} />
            </div>
          </div>
          {erroParceiro && <p role="alert" className="alerta">{erroParceiro}</p>}
          <button type="submit" className="botao" style={{ justifySelf: 'start' }}>Cadastrar parceiro</button>
        </form>
      </div>
    </section>
  );
}
