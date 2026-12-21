import { useEffect, useState } from 'react';
import { mensagemDeErro } from '../api/config';
import { pedidosDaEquipe } from '../api/pedidos';
import type { PedidoResumo } from '../api/tipos';
import ListaPedidos from '../components/Pedidos/ListaPedidos';
import '../styles/loja.css';
import '../styles/estoque.css';

/** Fila da loja online: entregas para separar e levar, reservas esperando o cliente. Atualiza a cada 20 s. */
export default function PedidosEquipe() {
  const [ativos, setAtivos] = useState(true);
  const [pedidos, setPedidos] = useState<PedidoResumo[] | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    let vivo = true;
    const carregar = () => pedidosDaEquipe(ativos)
      .then((p) => vivo && (setPedidos(p), setErro('')))
      .catch((e) => vivo && setErro(mensagemDeErro(e)));
    carregar();
    const timer = setInterval(carregar, 20_000);
    return () => {
      vivo = false;
      clearInterval(timer);
    };
  }, [ativos]);

  const entregas = pedidos?.filter((p) => p.tipo === 'ENTREGA') ?? [];
  const reservas = pedidos?.filter((p) => p.tipo === 'RETIRADA') ?? [];

  return (
    <section className="container pagina">
      <h1>Pedidos online</h1>
      <p className="pagina__sub">Entrega: separe, leve e marque cada passo. O cliente recebe um aviso a cada mudança.</p>
      <div className="filtros" role="group" aria-label="Mostrar">
        <button type="button" aria-pressed={ativos} onClick={() => setAtivos(true)}>Em aberto</button>
        <button type="button" aria-pressed={!ativos} onClick={() => setAtivos(false)}>Todos</button>
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {pedidos?.length === 0 && <p className="pagina__sub" style={{ marginTop: 16 }}>Nenhum pedido {ativos ? 'em aberto' : 'ainda'}.</p>}
      {entregas.length > 0 && (
        <>
          <h2 style={{ marginTop: 20 }}>Entregas</h2>
          <ListaPedidos pedidos={entregas} rotulo="Entregas" comCliente />
        </>
      )}
      {reservas.length > 0 && (
        <>
          <h2 style={{ marginTop: 20 }}>Reservas para retirar</h2>
          <ListaPedidos pedidos={reservas} rotulo="Reservas" comCliente />
        </>
      )}
    </section>
  );
}
