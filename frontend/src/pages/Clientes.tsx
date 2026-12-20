import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { buscarClientes, cadastrarCliente } from '../api/clientes';
import { mensagemDeErro } from '../api/config';
import type { ClienteResumo } from '../api/tipos';
import FormCliente from '../components/FormCliente';
import { formatarCpf, formatarTelefone } from '../utils/formatacao';

/** Balcão: acha o cliente pelo CPF (a partir do 3º dígito) ou pelo nome, ou cadastra um novo. */
export default function Clientes() {
  const navegar = useNavigate();
  const [busca, setBusca] = useState('');
  const [resultado, setResultado] = useState<ClienteResumo[]>([]);
  const [erro, setErro] = useState('');
  const [novo, setNovo] = useState(false);

  // Espera a pessoa parar de digitar por 250 ms antes de chamar a API (debounce).
  useEffect(() => {
    let ativo = true;
    const termo = busca.trim();
    const timer = setTimeout(() => {
      if (termo.length < 2) {
        setResultado([]);
        return;
      }
      buscarClientes(termo)
        .then((lista) => ativo && setResultado(lista))
        .catch((e) => ativo && setErro(mensagemDeErro(e)));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [busca]);

  if (novo) {
    return (
      <section className="container pagina">
        <h1>Novo cliente</h1>
        <p className="pagina__sub">Cadastro no balcão. O cliente pode criar a conta no app depois.</p>
        <FormCliente textoBotao="Cadastrar cliente"
          onSalvar={async (pedido) => {
            const criado = await cadastrarCliente(pedido);
            navegar(`/clientes/${criado.id}`);
          }} />
        <button type="button" className="botao botao--texto" style={{ marginTop: 12 }} onClick={() => setNovo(false)}>
          Voltar para a busca
        </button>
      </section>
    );
  }

  return (
    <section className="container pagina">
      <div className="cabecalho-secao">
        <h1>Clientes</h1>
        <button type="button" className="botao" onClick={() => setNovo(true)}>Novo cliente</button>
      </div>
      <div className="campo" style={{ maxWidth: 560, marginTop: 12 }}>
        <label htmlFor="busca">Buscar por CPF ou nome</label>
        <input id="busca" type="search" value={busca} onChange={(e) => setBusca(e.target.value)}
          placeholder="Digite 3 números do CPF ou parte do nome" autoComplete="off" />
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <ul className="lista" aria-label="Resultado da busca" style={{ maxWidth: 560 }}>
        {resultado.map((c) => (
          <li key={c.id} className="lista__item">
            <Link to={`/clientes/${c.id}`} style={{ textDecoration: 'none', color: 'inherit', flex: 1, minHeight: 44 }}>
              <strong>{c.nome}</strong>
              <small>CPF {formatarCpf(c.cpf)} · {formatarTelefone(c.telefone)}</small>
            </Link>
          </li>
        ))}
      </ul>
      {busca.trim().length >= 3 && resultado.length === 0 && !erro && (
        <p className="pagina__sub">Nenhum cliente encontrado.</p>
      )}
    </section>
  );
}
