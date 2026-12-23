import { useState, type FormEvent } from 'react';
import { mensagemDeErro } from '../../api/config';
import { useAuth } from '../../context/AuthContext';

export default function TrocarSenha() {
  const { trocarSenha } = useAuth();
  const [atual, setAtual] = useState('');
  const [nova, setNova] = useState('');
  const [erro, setErro] = useState('');
  const [ok, setOk] = useState(false);
  const [salvando, setSalvando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    setOk(false);
    setSalvando(true);
    try {
      await trocarSenha(atual, nova);
      setAtual('');
      setNova('');
      setOk(true);
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <div className="secao">
      <h2>Trocar senha</h2>
      <form className="form" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="senha-atual">Senha atual</label>
          <input id="senha-atual" type="password" autoComplete="current-password" value={atual} onChange={(e) => setAtual(e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="senha-nova">Nova senha</label>
          <input id="senha-nova" type="password" autoComplete="new-password" minLength={8} maxLength={72} value={nova}
            onChange={(e) => setNova(e.target.value)} required />
          <p className="campo__dica">Pelo menos 8 caracteres. Os outros aparelhos saem da conta.</p>
        </div>
        {erro && <p role="alert" className="alerta">{erro}</p>}
        {ok && <p role="status" className="aviso-ok">Senha trocada.</p>}
        <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Trocando…' : 'Trocar senha'}</button>
      </form>
    </div>
  );
}
