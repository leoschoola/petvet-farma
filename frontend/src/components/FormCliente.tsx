import { useState, type FormEvent } from 'react';
import { mensagemDeErro } from '../api/config';
import type { Cliente, ClientePedido, Endereco } from '../api/tipos';
import { cpfValido } from '../utils/cpf';
import { formatarCpf, mascararCep, mascararTelefone } from '../utils/formatacao';
import CamposEndereco, { ENDERECO_VAZIO } from './CamposEndereco';

interface Props {
  /** Sem inicial: cadastro novo (pede CPF). Com inicial: edição (CPF fixo). */
  inicial?: Cliente;
  textoBotao: string;
  onSalvar: (pedido: ClientePedido & { cpf: string }) => Promise<void>;
}

export default function FormCliente({ inicial, textoBotao, onSalvar }: Props) {
  const [nome, setNome] = useState(inicial?.nome ?? '');
  const [cpf, setCpf] = useState(inicial ? formatarCpf(inicial.cpf) : '');
  const [telefone, setTelefone] = useState(inicial ? mascararTelefone(inicial.telefone) : '');
  const [email, setEmail] = useState(inicial?.email ?? '');
  const [endereco, setEndereco] = useState<Endereco>(
    inicial ? { ...inicial.endereco, cep: mascararCep(inicial.endereco.cep) } : ENDERECO_VAZIO,
  );
  const [consentimento, setConsentimento] = useState(inicial?.consentimentoWhatsapp ?? false);
  const [erro, setErro] = useState('');
  const [ok, setOk] = useState('');
  const [salvando, setSalvando] = useState(false);

  const cpfComErro = !inicial && cpf.replace(/\D/g, '').length === 11 && !cpfValido(cpf);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (!inicial && !cpfValido(cpf)) {
      setErro('Confira o CPF.');
      return;
    }
    setErro('');
    setOk('');
    setSalvando(true);
    try {
      await onSalvar({ nome, cpf, telefone, email: email || undefined, endereco, consentimentoWhatsapp: consentimento });
      if (inicial) setOk('Dados salvos.');
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar}>
      <div className="campo">
        <label htmlFor="nome">Nome completo</label>
        <input id="nome" value={nome} onChange={(e) => setNome(e.target.value)} required maxLength={120} />
      </div>
      <div className="campo">
        <label htmlFor="cpf">CPF</label>
        <input id="cpf" inputMode="numeric" value={cpf} onChange={(e) => setCpf(formatarCpf(e.target.value))}
          readOnly={!!inicial} aria-invalid={cpfComErro} required />
        {inicial && <p className="campo__dica">O CPF identifica o cliente e não muda.</p>}
        {cpfComErro && <p className="campo__erro">CPF inválido.</p>}
      </div>
      <div className="campo">
        <label htmlFor="telefone">Celular (WhatsApp)</label>
        <input id="telefone" type="tel" value={telefone} onChange={(e) => setTelefone(mascararTelefone(e.target.value))} required />
      </div>
      <div className="campo">
        <label htmlFor="email">Email (opcional)</label>
        <input id="email" type="email" value={email} onChange={(e) => setEmail(e.target.value)} />
      </div>
      <CamposEndereco valor={endereco} onChange={setEndereco} />
      <label className="checkbox">
        <input type="checkbox" checked={consentimento} onChange={(e) => setConsentimento(e.target.checked)} />
        Aceita receber lembretes e avisos pelo WhatsApp
      </label>
      {inicial?.consentimentoEm && consentimento && (
        <p className="campo__dica">Consentimento dado em {new Date(inicial.consentimentoEm).toLocaleDateString('pt-BR')}.</p>
      )}
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {ok && <p role="status" className="aviso-ok">{ok}</p>}
      <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Salvando…' : textoBotao}</button>
    </form>
  );
}
