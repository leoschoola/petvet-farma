import { useState, type FormEvent } from 'react';
import { registrarVacina } from '../../api/clinica';
import { mensagemDeErro } from '../../api/config';
import { VACINAS, type Especie, type TipoVacina } from '../../api/tipos';

interface Props {
  petId: number;
  especie: Especie;
  onSalvo: () => void;
}

const hoje = () => new Date().toLocaleDateString('sv-SE');

export default function FormVacina({ petId, especie, onSalvo }: Props) {
  const opcoes = (Object.keys(VACINAS) as TipoVacina[]).filter((t) => VACINAS[t].especies.includes(especie));
  const [tipo, setTipo] = useState<TipoVacina | ''>('');
  const [aplicadaEm, setAplicadaEm] = useState(hoje());
  const [proximaDose, setProximaDose] = useState('');
  const [lote, setLote] = useState('');
  const [emOutroLugar, setEmOutroLugar] = useState(false);
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!tipo) return setErro('Escolha a vacina.');
    setErro('');
    setSalvando(true);
    try {
      await registrarVacina(petId, { tipo, aplicadaEm, proximaDose: proximaDose || null, lote: lote.trim() || null, naLoja: !emOutroLugar });
      onSalvo();
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label="Registrar vacina">
      <div className="campo">
        <label htmlFor="v-tipo">Vacina</label>
        <select id="v-tipo" value={tipo} onChange={(e) => setTipo(e.target.value as TipoVacina | '')} required>
          <option value="">Escolha</option>
          {opcoes.map((t) => <option key={t} value={t}>{VACINAS[t].nome}</option>)}
        </select>
      </div>
      <div className="linha-campos">
        <div className="campo">
          <label htmlFor="v-data">Aplicada em</label>
          <input id="v-data" type="date" max={hoje()} value={aplicadaEm} onChange={(e) => setAplicadaEm(e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="v-proxima">Próxima dose</label>
          <input id="v-proxima" type="date" value={proximaDose} onChange={(e) => setProximaDose(e.target.value)} aria-describedby="v-dica" />
        </div>
      </div>
      <p id="v-dica" className="campo__dica">Deixe a próxima dose vazia para 1 ano depois da aplicação.</p>
      <div className="campo">
        <label htmlFor="v-lote">Lote (opcional)</label>
        <input id="v-lote" value={lote} onChange={(e) => setLote(e.target.value)} maxLength={40} />
      </div>
      <label className="checkbox">
        <input type="checkbox" checked={emOutroLugar} onChange={(e) => setEmOutroLugar(e.target.checked)} />
        Aplicada em outro lugar (só para o lembrete)
      </label>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Salvando…' : 'Registrar vacina'}</button>
    </form>
  );
}
