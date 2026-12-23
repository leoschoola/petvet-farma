import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { excluirCadastro } from '../../api/clientes';
import { mensagemDeErro } from '../../api/config';
import { meuCredito } from '../../api/pedidos';
import { formatarMoeda } from '../../utils/formatacao';
import Modal from '../Modal';

interface Props {
  clienteId: number;
  /** true: o cliente excluindo a própria conta. false: o dono atendendo a um pedido na loja. */
  proprio: boolean;
  onExcluido: () => void;
}

export default function ExcluirCadastro({ clienteId, proprio, onExcluido }: Props) {
  const [aberto, setAberto] = useState(false);
  const [credito, setCredito] = useState(0);
  const [senha, setSenha] = useState('');
  const [erro, setErro] = useState('');
  const [excluindo, setExcluindo] = useState(false);

  function abrir() {
    setSenha('');
    setErro('');
    setAberto(true);
    if (proprio) meuCredito().then((c) => setCredito(c.saldo)).catch(() => undefined);
  }

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    setExcluindo(true);
    try {
      await excluirCadastro(clienteId, senha);
      onExcluido();
    } catch (falha) {
      setErro(mensagemDeErro(falha));
      setExcluindo(false);
    }
  }

  const titulo = proprio ? 'Excluir minha conta' : 'Excluir cadastro';
  return (
    <div className="secao">
      <h2>{titulo}</h2>
      <p className="pagina__sub">
        {proprio
          ? 'Apaga nome, CPF, contato e endereço. O prontuário dos pets fica guardado com a clínica, como a norma do CFMV exige. '
          : 'Só a pedido do cliente. Apaga os dados pessoais; vendas e prontuários continuam. '}
        <Link to="/privacidade">Saiba mais</Link>
      </p>
      <button type="button" className="botao botao--contorno" onClick={abrir}>{titulo}</button>
      <Modal titulo={titulo} aberto={aberto} onFechar={() => setAberto(false)}>
        <form className="form" onSubmit={enviar}>
          <p><strong>Não dá para desfazer.</strong> {proprio ? 'Você sai da conta e os seus pets saem do app.' : 'O cliente perde o acesso ao app e os pets são arquivados.'}</p>
          {credito > 0 && <p className="alerta">Você tem {formatarMoeda(credito)} de crédito na loja. Ele se perde com a conta.</p>}
          <div className="campo">
            <label htmlFor="senha-exclusao">Digite a sua senha para confirmar</label>
            <input id="senha-exclusao" type="password" autoComplete="current-password" value={senha} onChange={(e) => setSenha(e.target.value)} required />
          </div>
          {erro && <p role="alert" className="alerta">{erro}</p>}
          <button type="submit" className="botao" disabled={excluindo}>{excluindo ? 'Excluindo…' : 'Excluir de vez'}</button>
        </form>
      </Modal>
    </div>
  );
}
