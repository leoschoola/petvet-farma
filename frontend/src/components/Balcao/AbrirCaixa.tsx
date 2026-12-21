import { useState, type FormEvent } from 'react';
import { abrirCaixa } from '../../api/balcao';
import { mensagemDeErro } from '../../api/config';
import type { Caixa } from '../../api/tipos';
import { lerDecimal } from '../../utils/formatacao';

/** Abre o caixa do dia com o fundo de troco que fica na gaveta. */
export default function AbrirCaixa({ onAberto }: { onAberto: (c: Caixa) => void }) {
  const [valor, setValor] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    const numero = valor.trim() === '' ? 0 : lerDecimal(valor);
    if (!Number.isFinite(numero) || numero < 0) return setErro('Informe o fundo de troco, por exemplo 100 ou 0.');
    setEnviando(true);
    try {
      onAberto(await abrirCaixa(numero));
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="form caixa-fechado" onSubmit={enviar} aria-label="Abrir caixa">
      <p>O caixa está fechado. Conte o dinheiro de troco que fica na gaveta e abra o caixa do dia.</p>
      <div className="campo">
        <label htmlFor="abertura">Fundo de troco (R$)</label>
        <input id="abertura" inputMode="decimal" value={valor} onChange={(e) => setValor(e.target.value)} placeholder="0,00" />
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={enviando}>{enviando ? 'Abrindo…' : 'Abrir caixa'}</button>
    </form>
  );
}
