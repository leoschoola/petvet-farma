import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { mensagemDeErro } from '../api/config';
import { comprarDeNovo, marcarAvisosLidos, meuCredito, meusAvisos, meusPedidos } from '../api/pedidos';
import { type Avisos, type Credito, type PedidoResumo, type Recompra } from '../api/tipos';
import { useCarrinho } from '../context/CarrinhoContext';
import { formatarData, formatarMoeda } from '../utils/formatacao';
import ListaPedidos from '../components/Pedidos/ListaPedidos';
import '../styles/loja.css';

/** Área do cliente: avisos do pedido, pedidos, crédito e "comprar de novo". */
export default function MeusPedidos() {
  const [pedidos, setPedidos] = useState<PedidoResumo[] | null>(null);
  const [avisos, setAvisos] = useState<Avisos | null>(null);
  const [credito, setCredito] = useState<Credito | null>(null);
  const [recompra, setRecompra] = useState<Recompra[]>([]);
  const [erro, setErro] = useState('');
  const { itens, adicionar } = useCarrinho();

  useEffect(() => {
    let ativo = true;
    Promise.all([meusPedidos(), meusAvisos(), meuCredito(), comprarDeNovo()])
      .then(([p, a, c, r]) => {
        if (!ativo) return;
        setPedidos(p);
        setAvisos(a);
        setCredito(c);
        setRecompra(r);
        // Abriu a tela, leu os avisos: marca como lidos no servidor (a lista mostra os novos em negrito desta vez).
        if (a.naoLidas > 0) marcarAvisosLidos().catch(() => undefined);
      })
      .catch((e) => ativo && setErro(mensagemDeErro(e)));
    return () => {
      ativo = false;
    };
  }, []);

  return (
    <section className="container pagina">
      <h1>Meus pedidos</h1>
      {erro && <p role="alert" className="alerta">{erro}</p>}

      {avisos && avisos.avisos.length > 0 && (
        <>
          <h2>Avisos</h2>
          <ul className="avisos" aria-label="Avisos">
            {avisos.avisos.slice(0, 5).map((a) => (
              <li key={a.id} className={a.lida ? '' : 'novo'}>{a.texto}</li>
            ))}
          </ul>
        </>
      )}

      <h2 style={{ marginTop: 24 }}>Pedidos</h2>
      {pedidos?.length === 0 && <p className="pagina__sub">Você ainda não fez pedidos. <Link to="/produtos">Ver produtos</Link></p>}
      {pedidos && <ListaPedidos pedidos={pedidos} rotulo="Meus pedidos" />}

      {credito && credito.saldo > 0 && (
        <>
          <h2 style={{ marginTop: 24 }}>Crédito na loja: {formatarMoeda(credito.saldo)}</h2>
          <p className="pagina__sub">Abate na próxima compra online. O extrato mostra de onde veio cada valor.</p>
          <ul className="avisos" aria-label="Extrato de crédito">
            {credito.extrato.map((c, i) => (
              <li key={i}>{c.valor > 0 ? '+' : '−'} {formatarMoeda(Math.abs(c.valor))} · {c.motivo}</li>
            ))}
          </ul>
        </>
      )}

      {recompra.length > 0 && (
        <>
          <h2 style={{ marginTop: 24 }}>Comprar de novo</h2>
          <ul className="recompra" aria-label="Comprar de novo">
            {recompra.map((r) => (
              <li key={r.produto.id}>
                <span>
                  {r.produto.nome}
                  <small>Última compra em {formatarData(r.ultimaCompra)}{r.vezes > 1 ? ` · ${r.vezes} vezes` : ''}</small>
                </span>
                {r.produto.disponivel && !r.produto.exigeReceita ? (
                  <button type="button" className="botao botao--contorno" onClick={() => adicionar(r.produto)}
                    aria-label={`Adicionar ${r.produto.nome} ao carrinho`}>
                    {itens.some((i) => i.produtoId === r.produto.id) ? 'No carrinho' : 'Adicionar'}
                  </button>
                ) : (
                  <small>{r.produto.exigeReceita ? 'Só no balcão' : 'Esgotado'}</small>
                )}
              </li>
            ))}
          </ul>
        </>
      )}
    </section>
  );
}
