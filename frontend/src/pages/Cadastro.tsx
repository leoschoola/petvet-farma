import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { mensagemDeErro } from '../api/config';
import type { Endereco } from '../api/tipos';
import CamposEndereco, { ENDERECO_VAZIO } from '../components/CamposEndereco';
import { useAuth } from '../context/AuthContext';
import { cpfValido } from '../utils/cpf';
import { formatarCpf, mascararTelefone } from '../utils/formatacao';

export default function Cadastro() {
  const { cadastrar } = useAuth();
  const navegar = useNavigate();
  const [nome, setNome] = useState('');
  const [email, setEmail] = useState('');
  const [senha, setSenha] = useState('');
  const [cpf, setCpf] = useState('');
  const [telefone, setTelefone] = useState('');
  const [endereco, setEndereco] = useState<Endereco>(ENDERECO_VAZIO);
  const [consentimento, setConsentimento] = useState(false);
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  // Valida no front para avisar na hora; o back-end valida de novo (nunca confie no cliente).
  const cpfCompleto = cpf.replace(/\D/g, '').length === 11;
  const cpfComErro = cpfCompleto && !cpfValido(cpf);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!cpfValido(cpf)) {
      setErro('Confira o CPF.');
      return;
    }
    setErro('');
    setEnviando(true);
    try {
      await cadastrar({ nome, email, senha, cpf, telefone, endereco, consentimentoWhatsapp: consentimento });
      navegar('/meus-pets', { replace: true });
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className="container pagina">
      <h1>Criar conta</h1>
      <p className="pagina__sub">Cadastre-se para acompanhar seus pets, vacinas e pedidos.</p>
      <form className="form" onSubmit={enviar}>
        <div className="campo">
          <label htmlFor="nome">Nome completo</label>
          <input id="nome" autoComplete="name" value={nome} onChange={(e) => setNome(e.target.value)} required maxLength={120} />
        </div>
        <div className="campo">
          <label htmlFor="cpf">CPF</label>
          <input id="cpf" inputMode="numeric" value={cpf} onChange={(e) => setCpf(formatarCpf(e.target.value))}
            aria-invalid={cpfComErro} aria-describedby="erro-cpf" required />
          {cpfComErro && <p id="erro-cpf" className="campo__erro">CPF inválido.</p>}
        </div>
        <div className="campo">
          <label htmlFor="telefone">Celular (WhatsApp)</label>
          <input id="telefone" type="tel" autoComplete="tel" value={telefone}
            onChange={(e) => setTelefone(mascararTelefone(e.target.value))} required />
        </div>
        <div className="campo">
          <label htmlFor="email">Email</label>
          <input id="email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="senha">Senha</label>
          <input id="senha" type="password" autoComplete="new-password" minLength={8} maxLength={72} value={senha}
            onChange={(e) => setSenha(e.target.value)} required />
          <p className="campo__dica">Pelo menos 8 caracteres.</p>
        </div>
        <CamposEndereco valor={endereco} onChange={setEndereco} />
        <label className="checkbox">
          <input type="checkbox" checked={consentimento} onChange={(e) => setConsentimento(e.target.checked)} />
          Aceito receber lembretes de vacina e avisos da loja pelo WhatsApp. Posso cancelar quando quiser.
        </label>
        <p className="campo__dica">Veja o que guardamos e como apagar em <Link to="/privacidade">Privacidade</Link>.</p>
        {erro && <p role="alert" className="alerta">{erro}</p>}
        <button type="submit" className="botao" disabled={enviando}>{enviando ? 'Criando conta…' : 'Criar conta'}</button>
        <p>Já tem conta? <Link to="/entrar">Entrar</Link></p>
      </form>
    </section>
  );
}
