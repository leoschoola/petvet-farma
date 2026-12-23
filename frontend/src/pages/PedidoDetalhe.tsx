import { useCallback, useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import { mensagemDeErro } from '../api/config';
import { avancarPedido, buscarPedido, cancelarPedido, registrarRetirada } from '../api/pedidos';
import { NOME_FORMA, NOME_STATUS, type FormaPagamento, type Pedido, type StatusPedido } from '../api/tipos';
import { useAuth } from '../context/AuthContext';
import { formatarData, formatarMoeda, formatarQuantidade, lerDecimal } from '../utils/formatacao';
import '../styles/balcao.css';
import '../styles/estoque.css';
import '../styles/loja.css';

const CAMINHO: Record<'ENTREGA' | 'RETIRADA', StatusPedido[]> = {
  ENTREGA: ['RECEBIDO', 'SEPARANDO', 'SAIU_PARA_ENTREGA', 'ENTREGUE'],
  RETIRADA: ['RESERVADO', 'RETIRADO'],
};
const FORMAS: FormaPagamento[] = ['DINHEIRO', 'PIX', 'DEBITO', 'CREDITO'];
const hora = (iso: string) => new Date(iso).toLocaleString('pt-BR', { day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });

/** Acompanhar o pedido (cliente) ou tocar o pedido (equipe). A tela se atualiza sozinha a cada 20 s. */
export default function PedidoDetalhe() {
  const { id } = useParams();
  const { usuario } = useAuth();
  const local = useLocation();
  const acabouDeComprar = (local.state as { acabouDeComprar?: boolean } | null)?.acabouDeComprar;
  const [pedido, setPedido] = useState<Pedido | null>(null);
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [confirmarCancelar, setConfirmarCancelar] = useState(false);
  const [forma, setForma] = useState<FormaPagamento>('DINHEIRO');
  const [parcelas, setParcelas] = useState(1);
  const [recebido, setRecebido] = useState('');
  const opera = usuario?.perfil === 'DONO' || usuario?.perfil === 'FUNCIONARIO';

  const carregar = useCallback(() => buscarPedido(Number(id)).then(setPedido).catch((e) => setErro(mensagemDeErro(e))), [id]);

  useEffect(() => {
    carregar();
    const timer = setInterval(carregar, 20_000);
    return () => clearInterval(timer);
  }, [carregar]);

  async function agir(acao: () => Promise<Pedido>) {
    setErro('');
    setEnviando(true);
    try {
      setPedido(await acao());
      setConfirmarCancelar(false);
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  if (!pedido) {
    return <section className="container pagina">{erro ? <p role="alert" className="alerta">{erro}</p> : <p>Carregando…</p>}</section>;
  }

  const caminho = CAMINHO[pedido.tipo];
  const feitos = new Set(pedido.eventos.map((e) => e.status));
  const encerradoFora = pedido.status === 'CANCELADO' || pedido.status === 'EXPIRADO';
  const quando = (s: StatusPedido) => pedido.eventos.find((e) => e.status === s)?.em;
  const valorRecebido = forma === 'DINHEIRO' && recebido.trim() ? lerDecimal(recebido) : null;

  return (
    <section className="container pagina">
      <p className="pagina__sub" style={{ marginBottom: 4 }}>
        <Link to={opera ? '/pedidos' : '/meus-pedidos'}>{opera ? '← Pedidos' : '← Meus pedidos'}</Link>
      </p>
      <h1>{pedido.tipo === 'ENTREGA' ? 'Pedido' : 'Reserva'} #{pedido.id}</h1>
      {acabouDeComprar && <p className="sucesso" role="status">Pronto! {pedido.tipo === 'ENTREGA' ? 'Recebemos seu pedido.' : 'Sua reserva está confirmada.'}</p>}
      <p className="pagina__sub">
        {opera && <>{pedido.cliente} · </>}
        {pedido.tipo === 'ENTREGA' ? pedido.enderecoEntrega : `Retirar até ${formatarData(pedido.dataRetirada!)}, das 9h às 19h`}
      </p>

      <div className="loja__colunas">
        <div>
          <ol className="linha-tempo" aria-label="Andamento do pedido">
            {(encerradoFora ? pedido.eventos.map((e) => e.status) : caminho).map((s) => (
              <li key={s} className={s === pedido.status ? 'atual' : feitos.has(s) ? 'feito' : ''}
                aria-current={s === pedido.status ? 'step' : undefined}>
                {NOME_STATUS[s]}
                {quando(s) && <small>{hora(quando(s)!)}</small>}
              </li>
            ))}
          </ol>

          <ul className="carrinho" aria-label="Itens do pedido">
            {pedido.itens.map((i) => (
              <li key={i.produtoId}>
                <span className="carrinho__produto">
                  <span>{i.nome}</span>
                  <small>{formatarQuantidade(i.quantidade, i.tipoVenda)}</small>
                </span>
                <span>{formatarMoeda(i.total)}</span>
              </li>
            ))}
          </ul>
        </div>

        <div className="loja__fechar">
          <dl className="totais" aria-label="Valores do pedido">
            <div><dt>Produtos</dt><dd>{formatarMoeda(pedido.subtotal)}</dd></div>
            {pedido.frete > 0 && <div><dt>Frete</dt><dd>{formatarMoeda(pedido.frete)}</dd></div>}
            <div className="totais__total"><dt>Total</dt><dd>{formatarMoeda(pedido.total)}</dd></div>
            {pedido.creditoUsado > 0 && <div><dt>Pago com crédito</dt><dd>{formatarMoeda(pedido.creditoUsado)}</dd></div>}
            {pedido.pagoOnline > 0 && (
              <div><dt>Pago online ({pedido.metodoOnline === 'PIX' ? 'Pix' : 'cartão'})</dt><dd>{formatarMoeda(pedido.pagoOnline)}</dd></div>
            )}
            {pedido.restante !== null && pedido.status === 'RESERVADO' && (
              <div className="totais__troco"><dt>Pagar na loja</dt><dd>{formatarMoeda(pedido.restante)}</dd></div>
            )}
            {pedido.retiradaForma && (
              <div><dt>Pago na retirada ({NOME_FORMA[pedido.retiradaForma]})</dt><dd>{formatarMoeda(pedido.retiradaValor ?? 0)}</dd></div>
            )}
            {pedido.retiradaTroco != null && pedido.retiradaTroco > 0 && <div><dt>Troco</dt><dd>{formatarMoeda(pedido.retiradaTroco)}</dd></div>}
            {pedido.retiradaTaxaValor != null && pedido.retiradaTaxaValor > 0 && (
              <div><dt>Taxa do cartão</dt><dd>− {formatarMoeda(pedido.retiradaTaxaValor)}</dd></div>
            )}
          </dl>

          {pedido.status === 'EXPIRADO' && <p className="loja__nota">A reserva passou do dia. O sinal virou crédito para a próxima compra.</p>}
          {pedido.status === 'CANCELADO' && (
            <p className="loja__nota">
              {pedido.tipo === 'ENTREGA' ? 'O valor pago volta pelo mesmo meio de pagamento.' : 'O sinal virou crédito para a próxima compra.'}
            </p>
          )}

          {opera && pedido.proximoStatus && (
            <button type="button" className="botao botao--grande" disabled={enviando} onClick={() => agir(() => avancarPedido(pedido.id))}>
              Marcar: {NOME_STATUS[pedido.proximoStatus].toLowerCase()}
            </button>
          )}

          {opera && pedido.status === 'RESERVADO' && (
            <form onSubmit={(e) => {
              e.preventDefault();
              agir(() => registrarRetirada(pedido.id, forma, forma === 'CREDITO' ? parcelas : 1, valorRecebido));
            }}>
              <fieldset className="escolha campo">
                <legend>Cliente retirou: como pagou o restante?</legend>
                {FORMAS.map((f) => (
                  <label key={f}><input type="radio" name="forma" checked={forma === f} onChange={() => setForma(f)} />{NOME_FORMA[f]}</label>
                ))}
              </fieldset>
              {forma === 'CREDITO' && (
                <div className="campo">
                  <label htmlFor="parcelas">Parcelas</label>
                  <select id="parcelas" value={parcelas} onChange={(e) => setParcelas(Number(e.target.value))}>
                    {Array.from({ length: 12 }, (_, i) => i + 1).map((n) => <option key={n} value={n}>{n}x</option>)}
                  </select>
                </div>
              )}
              {forma === 'DINHEIRO' && (
                <div className="campo">
                  <label htmlFor="recebido">Valor recebido (R$)</label>
                  <input id="recebido" inputMode="decimal" value={recebido} onChange={(e) => setRecebido(e.target.value)} placeholder="0,00" />
                </div>
              )}
              <button type="submit" className="botao botao--grande" disabled={enviando}>Registrar retirada</button>
            </form>
          )}

          {erro && <p role="alert" className="alerta">{erro}</p>}

          {pedido.podeCancelar && (confirmarCancelar ? (
            <div style={{ display: 'grid', gap: 8 }}>
              <p className="loja__nota">
                {pedido.tipo === 'ENTREGA' ? 'O estoque volta e o pagamento é estornado.' : 'O estoque volta e o sinal vira crédito do cliente.'}
              </p>
              <button type="button" className="botao" disabled={enviando} onClick={() => agir(() => cancelarPedido(pedido.id))}>
                Confirmar cancelamento
              </button>
              <button type="button" className="botao botao--texto" onClick={() => setConfirmarCancelar(false)}>Voltar</button>
            </div>
          ) : (
            <button type="button" className="botao botao--contorno" onClick={() => setConfirmarCancelar(true)}>
              Cancelar {pedido.tipo === 'ENTREGA' ? 'pedido' : 'reserva'}
            </button>
          ))}
        </div>
      </div>
    </section>
  );
}
