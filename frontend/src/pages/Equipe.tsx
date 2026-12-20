import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { mensagemDeErro } from '../api/config';
import { alterarAtivo, cadastrarMembro, listarEquipe, type MembroPedido } from '../api/equipe';
import { NOME_PERFIL, type Usuario } from '../api/tipos';
import { useAuth } from '../context/AuthContext';

const PERFIS_EQUIPE: MembroPedido['perfil'][] = ['FUNCIONARIO', 'VETERINARIO', 'DONO'];

export default function Equipe() {
  const { usuario: eu } = useAuth();
  const [equipe, setEquipe] = useState<Usuario[]>([]);
  const [erro, setErro] = useState('');
  const [form, setForm] = useState<MembroPedido>({ nome: '', email: '', senha: '', perfil: 'FUNCIONARIO', crmv: '' });
  const [erroForm, setErroForm] = useState('');
  const [salvando, setSalvando] = useState(false);

  const carregar = useCallback(() => {
    listarEquipe().then(setEquipe).catch((e) => setErro(mensagemDeErro(e)));
  }, []);
  useEffect(carregar, [carregar]);

  async function alternar(membro: Usuario) {
    setErro('');
    try {
      await alterarAtivo(membro.id, !membro.ativo);
      carregar();
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErroForm('');
    setSalvando(true);
    try {
      await cadastrarMembro({ ...form, crmv: form.perfil === 'VETERINARIO' ? form.crmv : undefined });
      setForm({ nome: '', email: '', senha: '', perfil: 'FUNCIONARIO', crmv: '' });
      carregar();
    } catch (falha) {
      setErroForm(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  const mudar = (campo: keyof MembroPedido, valor: string) => setForm((f) => ({ ...f, [campo]: valor }));

  return (
    <section className="container pagina">
      <h1>Equipe</h1>
      <p className="pagina__sub">Quem entra no sistema pela loja. Desativar tira o acesso na hora.</p>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <ul className="lista" aria-label="Equipe" style={{ maxWidth: 640 }}>
        {equipe.map((m) => (
          <li key={m.id} className="lista__item">
            <div>
              <strong>{m.nome}</strong> {!m.ativo && <span className="selo selo--off">inativo</span>}
              <small>{NOME_PERFIL[m.perfil]}{m.crmv ? ` · ${m.crmv}` : ''} · {m.email}</small>
            </div>
            {m.id !== eu?.id && (
              <button type="button" className="botao botao--contorno" onClick={() => alternar(m)}
                aria-label={`${m.ativo ? 'Desativar' : 'Ativar'} ${m.nome}`}>
                {m.ativo ? 'Desativar' : 'Ativar'}
              </button>
            )}
          </li>
        ))}
      </ul>

      <div className="secao">
        <h2>Cadastrar na equipe</h2>
        <form className="form" onSubmit={enviar} aria-label="Cadastrar na equipe">
          <div className="campo">
            <label htmlFor="m-nome">Nome</label>
            <input id="m-nome" value={form.nome} onChange={(e) => mudar('nome', e.target.value)} required />
          </div>
          <div className="campo">
            <label htmlFor="m-email">Email</label>
            <input id="m-email" type="email" value={form.email} onChange={(e) => mudar('email', e.target.value)} required />
          </div>
          <div className="campo">
            <label htmlFor="m-senha">Senha inicial</label>
            <input id="m-senha" type="password" autoComplete="new-password" minLength={8} value={form.senha}
              onChange={(e) => mudar('senha', e.target.value)} required />
          </div>
          <fieldset className="escolha campo">
            <legend>Perfil</legend>
            {PERFIS_EQUIPE.map((p) => (
              <label key={p}>
                <input type="radio" name="perfil" checked={form.perfil === p} onChange={() => mudar('perfil', p)} />
                {NOME_PERFIL[p]}
              </label>
            ))}
          </fieldset>
          {form.perfil === 'VETERINARIO' && (
            <div className="campo">
              <label htmlFor="m-crmv">CRMV</label>
              <input id="m-crmv" value={form.crmv} onChange={(e) => mudar('crmv', e.target.value)} placeholder="CRMV-SP 00000" required />
            </div>
          )}
          {erroForm && <p role="alert" className="alerta">{erroForm}</p>}
          <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Salvando…' : 'Cadastrar'}</button>
        </form>
      </div>
    </section>
  );
}
