import { useState, type FormEvent } from 'react';
import { mensagemDeErro } from '../../api/config';
import type { Especie, Pet, PetPedido, Raca, Sexo } from '../../api/tipos';
import SeletorRaca from './SeletorRaca';

interface Props {
  inicial?: Pet;
  onSalvar: (pedido: PetPedido) => Promise<void>;
  onCancelar: () => void;
}

const hoje = () => new Date().toLocaleDateString('sv-SE'); // AAAA-MM-DD no fuso local

export default function FormPet({ inicial, onSalvar, onCancelar }: Props) {
  const [nome, setNome] = useState(inicial?.nome ?? '');
  const [especie, setEspecie] = useState<Especie>(inicial?.especie ?? 'CAO');
  const [raca, setRaca] = useState<Raca | null>(inicial?.raca ?? null);
  const [sexo, setSexo] = useState<Sexo>(inicial?.sexo ?? 'MACHO');
  const [nascimento, setNascimento] = useState(inicial?.dataNascimento ?? '');
  const [castrado, setCastrado] = useState(inicial?.castrado ?? false);
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!raca) {
      setErro('Escolha a raça (use SRD se não tiver raça definida).');
      return;
    }
    setErro('');
    setSalvando(true);
    try {
      await onSalvar({ nome: nome.trim(), racaId: raca.id, sexo, dataNascimento: nascimento, castrado });
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label={inicial ? 'Editar pet' : 'Novo pet'}>
      <div className="campo">
        <label htmlFor="nome-pet">Nome do pet</label>
        <input id="nome-pet" value={nome} onChange={(e) => setNome(e.target.value)} required maxLength={60} />
      </div>
      {/* A espécie não muda depois do cadastro: trocar cão por gato invalidaria raça e histórico. */}
      {!inicial && (
        <fieldset className="escolha campo">
          <legend>Espécie</legend>
          {(['CAO', 'GATO'] as Especie[]).map((op) => (
            <label key={op}>
              <input type="radio" name="especie" value={op} checked={especie === op}
                onChange={() => {
                  setEspecie(op);
                  setRaca(null);
                }} />
              {op === 'CAO' ? 'Cão' : 'Gato'}
            </label>
          ))}
        </fieldset>
      )}
      <SeletorRaca especie={especie} selecionada={raca} onEscolher={setRaca} />
      <fieldset className="escolha campo">
        <legend>Sexo</legend>
        {(['MACHO', 'FEMEA'] as Sexo[]).map((op) => (
          <label key={op}>
            <input type="radio" name="sexo" value={op} checked={sexo === op} onChange={() => setSexo(op)} />
            {op === 'MACHO' ? 'Macho' : 'Fêmea'}
          </label>
        ))}
      </fieldset>
      <div className="campo">
        <label htmlFor="nascimento">Data de nascimento</label>
        <input id="nascimento" type="date" max={hoje()} value={nascimento} onChange={(e) => setNascimento(e.target.value)} required />
        <p className="campo__dica">Não sabe o dia? Use uma data aproximada.</p>
      </div>
      <label className="checkbox">
        <input type="checkbox" checked={castrado} onChange={(e) => setCastrado(e.target.checked)} />
        Castrado
      </label>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Salvando…' : 'Salvar pet'}</button>
        <button type="button" className="botao botao--contorno" onClick={onCancelar}>Cancelar</button>
      </div>
    </form>
  );
}
