import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { buscarCliente } from '../api/clientes';
import { mensagemDeErro } from '../api/config';
import { consultarCep, criarPedido, meuCredito } from '../api/pedidos';
import type { Cliente, EntregaCep, MetodoPagamentoOnline, TipoPedido } from '../api/tipos';
import { useAuth } from '../context/AuthContext';
import { useCarrinho, type ItemCarrinho } from '../context/CarrinhoContext';
import { formatarData, formatarMoeda, formatarPreco, lerDecimal } from '../utils/formatacao';
import { calcularPedido, dataLocal, diasDeRetirada, PERCENTUAL_SINAL } from '../utils/pedido';
import { paraCentavos, paraReais, totalDoItemCentavos } from '../utils/venda';
import '../styles/balcao.css';
import '../styles/loja.css';

const DIA_SEMANA = new Intl.DateTimeFormat('pt-BR', { weekday: 'short' });
function nomeDoDia(iso: string): string {
  const hoje = new Date();
  if (iso === dataLocal(hoje)) return 'Hoje';
  if (iso === dataLocal(new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() + 1))) return 'Amanhã';
  return `${DIA_SEMANA.format(new Date(`${iso}T12:00:00`)).replace('.', '')} ${formatarData(iso).slice(0, 5)}`;
}

/** Campo de quantidade: unidades inteiras, ou kg com vírgula no granel (guarda gramas). */
function Quantidade({ item, onMudar }: { item: ItemCarrinho; onMudar: (q: number) => void }) {
  const inicial = item.tipoVenda === 'GRANEL' ? String(item.quantidade / 1000).replace('.', ',') : String(item.quantidade);
  const [texto, setTexto] = useState(inicial);
  return (
    <span className="carrinho__qtd">
      <label htmlFor={`qtd-${item.produtoId}`}>{item.tipoVenda === 'GRANEL' ? 'kg' : 'un.'}</label>
      <input id={`qtd-${item.produtoId}`} inputMode="decimal" value={texto} aria-label={`Quantidade de ${item.nome}`}
        onChange={(e) => {
          setTexto(e.target.value);
          const n = lerDecimal(e.target.value);
          if (!Number.isFinite(n) || n <= 0) return;
          if (item.tipoVenda === 'GRANEL') onMudar(Math.round(n * 1000));
          else if (Number.isInteger(n)) onMudar(n);
        }} />
    </span>
  );
}

/**
 * Fechar o pedido. A tela mostra uma prévia das contas, mas quem decide preço, frete, sinal,
 * crédito e estoque é a API: aqui vai só "quais produtos, quanto, como entregar e como pagar".
 */
export default function Carrinho() {
  const { usuario } = useAuth();
  const { itens, alterar, remover, limpar } = useCarrinho();
  const navegar = useNavigate();
  const [tipo, setTipo] = useState<TipoPedido>('ENTREGA');
  const [dias] = useState(() => diasDeRetirada());
  const [dia, setDia] = useState(dias[0]);
  const [metodo, setMetodo] = useState<MetodoPagamentoOnline>('PIX');
  const [recusar, setRecusar] = useState(false);
  const [usarCredito, setUsarCredito] = useState(true);
  const [cliente, setCliente] = useState<Cliente | null>(null);
  const [area, setArea] = useState<EntregaCep | null>(null);
  const [saldo, setSaldo] = useState(0);
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const ehCliente = usuario?.perfil === 'CLIENTE';

  useEffect(() => {
    if (!ehCliente || usuario?.clienteId == null) return;
    let ativo = true;
    buscarCliente(usuario.clienteId)
      .then(async (c) => {
        if (!ativo) return;
        setCliente(c);
        const a = await consultarCep(c.endereco.cep);
        if (ativo) {
          setArea(a);
          if (!a.atende) setTipo('RETIRADA');
        }
      })
      .catch(() => undefined);
    meuCredito().then((c) => ativo && setSaldo(c.saldo)).catch(() => undefined);
    return () => {
      ativo = false;
    };
  }, [ehCliente, usuario?.clienteId]);

  const totais = itens.map((i) => totalDoItemCentavos(i.preco, i.quantidade, i.tipoVenda));
  const conta = calcularPedido(totais, tipo, paraCentavos(saldo), usarCredito);
  const foraDaArea = area !== null && !area.atende;

  async function finalizar() {
    setErro('');
    setEnviando(true);
    try {
      const pedido = await criarPedido({
        tipo,
        itens: itens.map((i) => ({ produtoId: i.produtoId, quantidade: i.quantidade })),
        dataRetirada: tipo === 'RETIRADA' ? dia : null,
        usarCredito,
        pagamento: conta.pagarOnline > 0 ? { metodo, simularRecusa: recusar } : null,
      });
      limpar();
      navegar(`/pedidos/${pedido.id}`, { state: { acabouDeComprar: true } });
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  if (usuario && !ehCliente) {
    return (
      <section className="container pagina">
        <h1>Carrinho</h1>
        <p className="pagina__sub">A equipe vende pelo <Link to="/balcao">balcão</Link>. A loja online é para clientes.</p>
      </section>
    );
  }

  return (
    <section className="container pagina">
      <h1>Carrinho</h1>
      {itens.length === 0 ? (
        <p className="pagina__sub">Seu carrinho está vazio. <Link to="/produtos">Ver produtos</Link></p>
      ) : (
        <div className="loja__colunas">
          <div>
            <ul className="carrinho" aria-label="Itens do carrinho">
              {itens.map((i, n) => (
                <li key={i.produtoId}>
                  <span className="carrinho__produto">
                    <span>{i.nome}</span>
                    <small>{formatarPreco(i.preco, i.tipoVenda)} · {formatarMoeda(paraReais(totais[n]))}</small>
                  </span>
                  <Quantidade item={i} onMudar={(q) => alterar(i.produtoId, q)} />
                  <button type="button" className="botao botao--texto" onClick={() => remover(i.produtoId)}
                    aria-label={`Tirar ${i.nome} do carrinho`}>Tirar</button>
                </li>
              ))}
            </ul>
            <p className="pagina__sub" style={{ marginTop: 12 }}><Link to="/produtos">Continuar comprando</Link></p>
          </div>

          <div className="loja__fechar">
            <fieldset className="escolha campo">
              <legend>Como você quer receber?</legend>
              <label>
                <input type="radio" name="tipo" checked={tipo === 'ENTREGA'} disabled={foraDaArea} onChange={() => setTipo('ENTREGA')} />
                Entrega (R$ 5)
              </label>
              <label>
                <input type="radio" name="tipo" checked={tipo === 'RETIRADA'} onChange={() => setTipo('RETIRADA')} />
                Retirar na loja
              </label>
            </fieldset>

            {tipo === 'ENTREGA' && cliente && (
              <p className="loja__nota">
                Entregamos em {cliente.endereco.logradouro}, {cliente.endereco.numero} ({area?.regiao ?? cliente.endereco.bairro}).{' '}
                <Link to="/minha-conta">Trocar endereço</Link>
              </p>
            )}
            {foraDaArea && (
              <p className="loja__nota">Seu CEP {area.cep} fica fora dos 3 km de entrega. Dá para reservar e retirar na loja.</p>
            )}
            {tipo === 'RETIRADA' && (
              <>
                <fieldset className="escolha campo">
                  <legend>Dia da retirada</legend>
                  {dias.map((d) => (
                    <label key={d}>
                      <input type="radio" name="dia" checked={dia === d} onChange={() => setDia(d)} />
                      {nomeDoDia(d)}
                    </label>
                  ))}
                </fieldset>
                <p className="loja__nota">
                  Você paga {PERCENTUAL_SINAL}% agora e o resto na loja. Se não retirar até o fim do dia escolhido, o sinal vira
                  crédito para a próxima compra.
                </p>
              </>
            )}

            {saldo > 0 && (
              <label className="loja__credito">
                <input type="checkbox" checked={usarCredito} onChange={(e) => setUsarCredito(e.target.checked)} />
                Usar meu crédito ({formatarMoeda(saldo)})
              </label>
            )}

            <dl className="totais" aria-label="Totais do pedido">
              <div><dt>Produtos</dt><dd>{formatarMoeda(paraReais(conta.subtotal))}</dd></div>
              {conta.frete > 0 && <div><dt>Frete</dt><dd>{formatarMoeda(paraReais(conta.frete))}</dd></div>}
              <div className="totais__total"><dt>Total</dt><dd>{formatarMoeda(paraReais(conta.total))}</dd></div>
              {tipo === 'RETIRADA' && <div><dt>Sinal agora ({PERCENTUAL_SINAL}%)</dt><dd>{formatarMoeda(paraReais(conta.devidoAgora))}</dd></div>}
              {conta.creditoUsado > 0 && <div><dt>Crédito</dt><dd>− {formatarMoeda(paraReais(conta.creditoUsado))}</dd></div>}
              <div className="totais__troco"><dt>Pagar agora</dt><dd>{formatarMoeda(paraReais(conta.pagarOnline))}</dd></div>
            </dl>

            {usuario ? (
              <>
                {conta.pagarOnline > 0 && (
                  <>
                    <fieldset className="escolha campo">
                      <legend>Pagamento (simulado)</legend>
                      <label><input type="radio" name="metodo" checked={metodo === 'PIX'} onChange={() => setMetodo('PIX')} />Pix</label>
                      <label><input type="radio" name="metodo" checked={metodo === 'CARTAO'} onChange={() => setMetodo('CARTAO')} />Cartão</label>
                    </fieldset>
                    <p className="loja__nota">
                      Projeto de portfólio: nenhum pagamento de verdade acontece e nenhum dado de cartão é pedido.
                    </p>
                    <label className="loja__credito">
                      <input type="checkbox" checked={recusar} onChange={(e) => setRecusar(e.target.checked)} />
                      Simular pagamento recusado
                    </label>
                  </>
                )}
                {erro && <p role="alert" className="alerta">{erro}</p>}
                <button type="button" className="botao botao--grande" onClick={finalizar} disabled={enviando}>
                  {enviando ? 'Enviando…' : tipo === 'ENTREGA' ? 'Fazer pedido' : 'Reservar'}
                </button>
              </>
            ) : (
              <Link to="/entrar" state={{ voltarPara: '/carrinho' }} className="botao botao--grande">Entrar para finalizar</Link>
            )}
          </div>
        </div>
      )}
    </section>
  );
}
