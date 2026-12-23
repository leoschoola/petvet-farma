import { useEffect, useRef, useState } from 'react';
import { buscarCep } from '../../api/cep';
import type { Endereco } from '../../api/tipos';
import { mascararCep } from '../../utils/formatacao';

interface Props {
  valor: Endereco;
  onChange: (endereco: Endereco) => void;
}

export const ENDERECO_VAZIO: Endereco = {
  cep: '', logradouro: '', numero: '', complemento: '', bairro: '', cidade: '', uf: '',
};

/** CEP preenche rua, bairro, cidade e UF; a pessoa só completa número e complemento. */
export default function CamposEndereco({ valor, onChange }: Props) {
  const [aviso, setAviso] = useState('');
  // A busca do CEP demora: quando ela volta, a pessoa pode já ter digitado o número. A ref traz o valor de agora.
  const atual = useRef(valor);
  useEffect(() => {
    atual.current = valor;
  }, [valor]);
  const mudar = (campo: keyof Endereco, v: string) => onChange({ ...valor, [campo]: v });

  async function aoMudarCep(digitado: string) {
    const cep = mascararCep(digitado);
    onChange({ ...valor, cep });
    setAviso('');
    if (cep.replace(/\D/g, '').length === 8) {
      const achado = await buscarCep(cep);
      if (atual.current.cep !== cep) return; // trocou o CEP enquanto buscava
      if (achado) onChange({ ...atual.current, ...achado });
      else setAviso('CEP não encontrado. Preencha o endereço à mão.');
    }
  }

  return (
    <>
      <div className="campo">
        <label htmlFor="cep">CEP</label>
        <input id="cep" inputMode="numeric" autoComplete="postal-code" value={valor.cep}
          onChange={(e) => aoMudarCep(e.target.value)} placeholder="00000-000" required />
        {aviso && <p className="campo__dica">{aviso}</p>}
      </div>
      <div className="campo">
        <label htmlFor="logradouro">Rua</label>
        <input id="logradouro" autoComplete="address-line1" value={valor.logradouro}
          onChange={(e) => mudar('logradouro', e.target.value)} required />
      </div>
      <div className="linha-campos">
        <div className="campo">
          <label htmlFor="numero">Número</label>
          <input id="numero" value={valor.numero} onChange={(e) => mudar('numero', e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="complemento">Complemento</label>
          <input id="complemento" value={valor.complemento ?? ''} onChange={(e) => mudar('complemento', e.target.value)} />
        </div>
      </div>
      <div className="campo">
        <label htmlFor="bairro">Bairro</label>
        <input id="bairro" value={valor.bairro} onChange={(e) => mudar('bairro', e.target.value)} required />
      </div>
      <div className="linha-campos">
        <div className="campo">
          <label htmlFor="cidade">Cidade</label>
          <input id="cidade" autoComplete="address-level2" value={valor.cidade}
            onChange={(e) => mudar('cidade', e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="uf">UF</label>
          <input id="uf" maxLength={2} autoComplete="address-level1" value={valor.uf}
            onChange={(e) => mudar('uf', e.target.value.toUpperCase())} required />
        </div>
      </div>
    </>
  );
}
