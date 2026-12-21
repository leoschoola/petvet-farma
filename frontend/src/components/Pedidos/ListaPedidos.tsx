import { Link } from 'react-router-dom';
import { NOME_STATUS, type PedidoResumo, type StatusPedido } from '../../api/tipos';
import { formatarData, formatarMoeda } from '../../utils/formatacao';

const ATIVOS: StatusPedido[] = ['RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA', 'RESERVADO'];

/** Lista de pedidos usada pelo cliente e pela equipe. */
export default function ListaPedidos({ pedidos, rotulo, comCliente = false }: { pedidos: PedidoResumo[]; rotulo: string; comCliente?: boolean }) {
  return (
    <ul className="pedidos" aria-label={rotulo}>
      {pedidos.map((p) => (
        <li key={p.id}>
          <Link to={`/pedidos/${p.id}`}>
            <strong>#{p.id} · {p.tipo === 'ENTREGA' ? 'Entrega' : 'Retirada'}</strong>
            <span className={`selo selo--status${ATIVOS.includes(p.status) ? ' selo--ativo' : ''}`}>{NOME_STATUS[p.status]}</span>
            <small>
              {comCliente ? `${p.cliente} · ` : ''}{formatarMoeda(p.total)}
              {p.dataRetirada ? ` · retirar até ${formatarData(p.dataRetirada)}` : ` · ${new Date(p.criadoEm).toLocaleDateString('pt-BR')}`}
            </small>
          </Link>
        </li>
      ))}
    </ul>
  );
}
