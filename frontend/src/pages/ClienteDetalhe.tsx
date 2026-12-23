import { useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { atualizarCliente, buscarCliente } from '../api/clientes';
import { mensagemDeErro } from '../api/config';
import type { Cliente } from '../api/tipos';
import ExcluirCadastro from '../components/Conta/ExcluirCadastro';
import FormCliente from '../components/FormCliente';
import ListaPets from '../components/Pets/ListaPets';
import { useAuth } from '../context/AuthContext';
import { formatarCpf } from '../utils/formatacao';

export default function ClienteDetalhe() {
  const id = Number(useParams().id);
  const navegar = useNavigate();
  const { usuario } = useAuth();
  const [cliente, setCliente] = useState<Cliente | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    buscarCliente(id).then(setCliente).catch((e) => setErro(mensagemDeErro(e)));
  }, [id]);

  return (
    <section className="container pagina">
      <Link to="/clientes">← Clientes</Link>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {cliente && (
        <>
          <h1 style={{ marginTop: 12 }}>{cliente.nome}</h1>
          <p className="pagina__sub">
            CPF {formatarCpf(cliente.cpf)} · {cliente.temConta ? 'tem conta no app' : 'sem conta no app'}
          </p>
          <div className="secao">
            <h2>Pets</h2>
            <ListaPets clienteId={cliente.id} />
          </div>
          <div className="secao">
            <h2>Dados do cliente</h2>
            <FormCliente key={cliente.id} inicial={cliente} textoBotao="Salvar dados"
              onSalvar={async (pedido) => setCliente(await atualizarCliente(cliente.id, pedido))} />
          </div>
          {usuario?.perfil === 'DONO' && (
            <ExcluirCadastro clienteId={cliente.id} proprio={false} onExcluido={() => navegar('/clientes', { replace: true })} />
          )}
        </>
      )}
    </section>
  );
}
