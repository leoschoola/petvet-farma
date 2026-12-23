import { useState, type FormEvent } from 'react';
import { anularVacina } from '../../api/clinica';
import { mensagemDeErro } from '../../api/config';
import type { Vacina } from '../../api/tipos';
import { formatarData } from '../../utils/formatacao';

export default function FormAnularVacina({ vacina, onSalvo }: { vacina: Vacina; onSalvo: () => void }) {
  const [motivo, setMotivo] = useState('');
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    setSalvando(true);
    try {
      await anularVacina(vacina.id, motivo);
      onSalvo();
    } catch (falha) {
      setErro(mensagemDeErro(falha));
      setSalvando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label="Anular vacina">
      <p style={{ margin: 0 }}>
        {vacina.nome}, aplicada em {formatarData(vacina.aplicadaEm)}. O registro continua no histórico, marcado como anulado,
        e deixa de contar nos lembretes.
      </p>
      <div className="campo">
        <label htmlFor="anular-motivo">O que está errado</label>
        <input id="anular-motivo" value={motivo} onChange={(e) => setMotivo(e.target.value)} maxLength={200} required />
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={salvando}>Anular registro</button>
    </form>
  );
}
