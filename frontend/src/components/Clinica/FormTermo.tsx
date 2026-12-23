import { useState, type FormEvent } from 'react';
import { baixarTermoEmBranco, registrarTermo } from '../../api/clinica';
import { mensagemDeErro } from '../../api/config';
import { NOME_TERMO, type StatusTermo, type Termo, type TipoTermo } from '../../api/tipos';

interface Props {
  petId: number;
  tutor: string;
  /** Aberto de dentro de uma cirurgia, já vem no tipo certo. */
  tipoInicial?: TipoTermo;
  onSalvo: (termo: Termo) => void;
}

export default function FormTermo({ petId, tutor, tipoInicial = 'CIRURGIA', onSalvo }: Props) {
  const [tipo, setTipo] = useState<TipoTermo>(tipoInicial);
  const [procedimento, setProcedimento] = useState('');
  const [riscos, setRiscos] = useState('');
  const [status, setStatus] = useState<StatusTermo>('ASSINADO');
  const [responsavelNome, setResponsavel] = useState(tutor);
  const [testemunha1, setTestemunha1] = useState('');
  const [testemunha2, setTestemunha2] = useState('');
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    setSalvando(true);
    try {
      const termo = await registrarTermo(petId, { tipo, procedimento, riscos, status, responsavelNome,
        testemunha1: testemunha1.trim() || null, testemunha2: testemunha2.trim() || null });
      onSalvo(termo);
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label="Registrar termo">
      <fieldset className="escolha campo">
        <legend>Termo de</legend>
        {(Object.keys(NOME_TERMO) as TipoTermo[]).map((t) => (
          <label key={t}>
            <input type="radio" name="termo-tipo" checked={tipo === t} onChange={() => setTipo(t)} />
            {NOME_TERMO[t]}
          </label>
        ))}
      </fieldset>
      <div className="campo">
        <label htmlFor="t-procedimento">Procedimento</label>
        <input id="t-procedimento" value={procedimento} onChange={(e) => setProcedimento(e.target.value)} maxLength={200} required />
      </div>
      <button type="button" className="botao botao--contorno"
        onClick={() => baixarTermoEmBranco(petId, tipo, procedimento).catch((e) => setErro(mensagemDeErro(e)))}>
        Baixar termo em branco (PDF)
      </button>
      <div className="campo">
        <label htmlFor="t-riscos">Riscos explicados ao tutor</label>
        <textarea id="t-riscos" value={riscos} onChange={(e) => setRiscos(e.target.value)} maxLength={2000} required />
      </div>
      <fieldset className="escolha campo">
        <legend>Decisão do tutor</legend>
        <label>
          <input type="radio" name="termo-status" checked={status === 'ASSINADO'} onChange={() => setStatus('ASSINADO')} />
          Assinou
        </label>
        <label>
          <input type="radio" name="termo-status" checked={status === 'RECUSADO'} onChange={() => setStatus('RECUSADO')} />
          Recusou
        </label>
      </fieldset>
      <div className="campo">
        <label htmlFor="t-responsavel">Responsável pelo pet</label>
        <input id="t-responsavel" value={responsavelNome} onChange={(e) => setResponsavel(e.target.value)} maxLength={120} required />
      </div>
      {status === 'RECUSADO' && (
        <div className="linha-campos">
          <div className="campo">
            <label htmlFor="t-t1">Testemunha 1</label>
            <input id="t-t1" value={testemunha1} onChange={(e) => setTestemunha1(e.target.value)} maxLength={120} />
          </div>
          <div className="campo">
            <label htmlFor="t-t2">Testemunha 2</label>
            <input id="t-t2" value={testemunha2} onChange={(e) => setTestemunha2(e.target.value)} maxLength={120} />
          </div>
        </div>
      )}
      <p className="campo__dica">Registre depois de o tutor assinar no papel. O registro não pode ser alterado.</p>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Salvando…' : 'Registrar termo'}</button>
    </form>
  );
}
