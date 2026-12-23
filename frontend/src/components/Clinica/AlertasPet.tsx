import { useState, type FormEvent } from 'react';
import { salvarFicha } from '../../api/clinica';
import { mensagemDeErro } from '../../api/config';
import type { FichaClinica } from '../../api/tipos';

const CAMPOS = [
  ['alergias', 'Alergias'],
  ['problemasAtivos', 'Problemas ativos'],
  ['usoContinuo', 'Uso contínuo'],
  ['pendencias', 'Pendências'],
] as const;

interface Props {
  petId: number;
  alertas: FichaClinica;
  /** Sem isto, só leitura (dentro do atendimento). */
  onSalvo?: (nova: FichaClinica) => void;
}

/** O que precisa ser visto antes de qualquer conduta, mesmo por quem nunca atendeu o pet. */
export default function AlertasPet({ petId, alertas, onSalvo }: Props) {
  const [editando, setEditando] = useState(false);
  const [form, setForm] = useState<Record<string, string>>({});
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);

  function editar() {
    setForm(Object.fromEntries(CAMPOS.map(([c]) => [c, alertas[c] ?? ''])));
    setEditando(true);
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    setSalvando(true);
    try {
      const nova = await salvarFicha(petId, {
        alergias: form.alergias || null, problemasAtivos: form.problemasAtivos || null, usoContinuo: form.usoContinuo || null,
        pendencias: form.pendencias || null, versao: alertas.versao,
      });
      onSalvo?.(nova);
      setEditando(false);
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  if (editando) {
    return (
      <form className="form ficha-topo" onSubmit={enviar} aria-label="Editar alertas">
        {CAMPOS.map(([campo, nome]) => (
          <div key={campo} className="campo">
            <label htmlFor={`a-${campo}`}>{nome}</label>
            <input id={`a-${campo}`} value={form[campo]} maxLength={500}
              onChange={(e) => setForm((f) => ({ ...f, [campo]: e.target.value }))} />
          </div>
        ))}
        {erro && <p role="alert" className="alerta">{erro}</p>}
        <div style={{ display: 'flex', gap: 8 }}>
          <button type="submit" className="botao" disabled={salvando}>Salvar alertas</button>
          <button type="button" className="botao botao--texto" onClick={() => setEditando(false)}>Cancelar</button>
        </div>
      </form>
    );
  }

  return (
    <section className="ficha-topo" aria-label="Alertas do paciente">
      <dl>
        {CAMPOS.map(([campo, nome]) => (
          <div key={campo} className={campo === 'alergias' && alertas.alergias ? 'alergia' : undefined}>
            <dt>{nome}</dt>
            <dd>{alertas[campo] ?? 'Nada registrado'}</dd>
          </div>
        ))}
      </dl>
      {onSalvo && <button type="button" className="botao botao--texto" style={{ paddingLeft: 0 }} onClick={editar}>Editar alertas</button>}
    </section>
  );
}
