import { useState, type FormEvent } from 'react';
import { baixarDeclaracao, baixarProntuario, registrarAdendo } from '../../api/clinica';
import { mensagemDeErro } from '../../api/config';
import type { Atendimento } from '../../api/tipos';
import { formatarQuantidade } from '../../utils/formatacao';

const dataHora = (iso: string) => new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });
const decimal = (n: number) => String(n).replace('.', ',');

function Parte({ titulo, texto }: { titulo: string; texto: string | null }) {
  if (!texto) return null;
  return (
    <>
      <h2>{titulo}</h2>
      <p>{texto}</p>
    </>
  );
}

/** Atendimento que não se edita: assinado, ou rascunho de outra veterinária. */
export default function LeituraAtendimento({ atendimento: a, onMudou }: { atendimento: Atendimento; onMudou: (a: Atendimento) => void }) {
  const [texto, setTexto] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const assinado = a.status === 'ASSINADO';
  const falhou = (e: unknown) => setErro(mensagemDeErro(e));

  async function enviar(e: FormEvent) {
    e.preventDefault();
    // Adendo não se apaga: clique duplo gravaria dois para sempre.
    if (enviando) return;
    setErro('');
    setEnviando(true);
    try {
      onMudou(await registrarAdendo(a.id, texto));
      setTexto('');
    } catch (falha) {
      falhou(falha);
    } finally {
      setEnviando(false);
    }
  }

  return (
    <article className="leitura" aria-label="Prontuário">
      {assinado ? (
        <p role="status" className="aviso-ok" style={{ maxWidth: 'none', marginTop: 16 }}>
          Assinado por {a.veterinaria} ({a.crmv}) em {dataHora(a.assinadoEm as string)}
        </p>
      ) : <p className="alerta" style={{ maxWidth: 'none', marginTop: 16 }}>Rascunho de {a.veterinaria}: só ela edita e assina.</p>}
      <Parte titulo="Próximos passos" texto={a.proximosPassos} />
      <Parte titulo="Queixa principal" texto={a.queixa} />
      <Parte titulo="S: o que o tutor contou" texto={a.subjetivo} />
      <Parte titulo="O: exame físico" texto={[
        a.pesoKg !== null && `Peso ${decimal(a.pesoKg)} kg`, a.temperatura !== null && `Temperatura ${decimal(a.temperatura)} °C`, a.objetivo,
      ].filter(Boolean).join('\n') || null} />
      <Parte titulo="A: avaliação" texto={a.avaliacao} />
      <Parte titulo="P: plano" texto={a.plano} />
      <Parte titulo="Termo" texto={a.termo && `${a.termo.procedimento}, assinado por ${a.termo.responsavelNome}`} />
      <Parte titulo="Receita" texto={a.prescricoes.map((r) =>
        `${formatarQuantidade(r.quantidade, r.tipoVenda)} ${r.produto}: ${r.posologia}${r.numeroNotificacao ? ` (notificação ${r.numeroNotificacao})` : ''}`).join('\n') || null} />
      <Parte titulo="Exames pedidos" texto={a.exames.map((e) => `${e.exame}, com ${e.parceiroIndicado}`).join('\n') || null} />

      {assinado && (
        <>
          <h2>Adendos</h2>
          {a.adendos.length === 0 && <p className="pagina__sub">Nenhum adendo.</p>}
          {a.adendos.map((x) => (
            <div key={x.id} className="adendo">
              <p>{x.texto}</p>
              <small>{x.autora} ({x.crmv}), {dataHora(x.criadoEm)}</small>
            </div>
          ))}
          <form className="form" style={{ marginTop: 16 }} onSubmit={enviar} aria-label="Novo adendo">
            <div className="campo">
              <label htmlFor="adendo">Acrescentar um adendo</label>
              <textarea id="adendo" value={texto} onChange={(e) => setTexto(e.target.value)} maxLength={2000} required />
            </div>
            <button type="submit" className="botao" style={{ justifySelf: 'start' }} disabled={enviando}>Registrar adendo</button>
          </form>
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap', marginTop: 24 }}>
            <button type="button" className="botao botao--contorno" onClick={() => baixarProntuario(a.id).catch(falhou)}>Prontuário (PDF)</button>
            <button type="button" className="botao botao--contorno" onClick={() => baixarDeclaracao(a.id).catch(falhou)}>Declaração de comparecimento (PDF)</button>
          </div>
        </>
      )}
      {erro && <p role="alert" className="alerta">{erro}</p>}
    </article>
  );
}
