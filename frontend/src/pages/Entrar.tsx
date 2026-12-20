import { useState, type FormEvent } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { mensagemDeErro, USAR_MOCK } from '../api/config';
import { CONTAS_DEMO, SENHA_DEMO } from '../api/mock/dados';
import { useAuth } from '../context/AuthContext';
import { inicioDoPerfil } from '../utils/perfil';

export default function Entrar() {
  const { entrar } = useAuth();
  const navegar = useNavigate();
  const local = useLocation();
  const [email, setEmail] = useState('');
  const [senha, setSenha] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  async function fazerLogin(emailUsado: string, senhaUsada: string) {
    setErro('');
    setEnviando(true);
    try {
      const usuario = await entrar(emailUsado, senhaUsada);
      const voltarPara = (local.state as { voltarPara?: string } | null)?.voltarPara;
      navegar(voltarPara ?? inicioDoPerfil(usuario), { replace: true });
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  function enviar(e: FormEvent) {
    e.preventDefault();
    fazerLogin(email, senha);
  }

  return (
    <section className="container pagina">
      <h1>Entrar</h1>
      <p className="pagina__sub">Clientes, equipe e veterinária entram pelo mesmo lugar.</p>
      <form className="form" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="email">Email</label>
          <input id="email" type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="senha">Senha</label>
          <input id="senha" type="password" autoComplete="current-password" value={senha} onChange={(e) => setSenha(e.target.value)} required />
        </div>
        {erro && <p role="alert" className="alerta">{erro}</p>}
        <button type="submit" className="botao" disabled={enviando}>{enviando ? 'Entrando…' : 'Entrar'}</button>
        <p>Ainda não tem conta? <Link to="/cadastro">Cadastre-se</Link></p>
      </form>

      {USAR_MOCK && (
        <div className="secao" style={{ maxWidth: 560 }}>
          <span className="rotulo">Entrar como (demonstração)</span>
          <ul className="lista">
            {CONTAS_DEMO.map((conta) => (
              <li key={conta.email}>
                <button type="button" className="lista__item" disabled={enviando}
                  style={{ width: '100%', minHeight: 52, background: 'none', border: 0, borderBottom: '1px solid var(--cor-borda)', cursor: 'pointer', fontSize: 16, textAlign: 'left' }}
                  onClick={() => fazerLogin(conta.email, SENHA_DEMO)}>
                  <span>{conta.descricao}</span>
                  <span aria-hidden="true" style={{ color: 'var(--cor-marca)' }}>→</span>
                </button>
              </li>
            ))}
          </ul>
        </div>
      )}
    </section>
  );
}
