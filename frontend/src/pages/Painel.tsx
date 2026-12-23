import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { mensagemDeErro } from '../api/config';
import { buscarPainel } from '../api/retencao';
import type { OrigemVenda, Painel as DadosPainel } from '../api/tipos';
import GraficoVendas from '../components/Painel/GraficoVendas';
import { formatarMoeda, formatarQuantidade } from '../utils/formatacao';
import { comparar } from '../utils/painel';

const PERIODOS = [
  { nome: 'Hoje', dias: 1 }, { nome: '7 dias', dias: 7 }, { nome: '30 dias', dias: 30 }, { nome: '90 dias', dias: 90 },
];
const NOME_ORIGEM: Record<OrigemVenda, string> = { BALCAO: 'Balcão', ENTREGA: 'Entrega', RETIRADA: 'Retirada na loja' };

const haDias = (dias: number) => {
  const d = new Date();
  d.setDate(d.getDate() - dias);
  return d.toLocaleDateString('sv-SE');
};
const plural = (n: number, um: string, varios: string) => `${n} ${n === 1 ? um : varios}`;

/** O que pede uma ação agora, cada linha com o link para resolver. */
function Atencao({ agora }: { agora: DadosPainel['agora'] }) {
  return (
    <div className="secao">
      <h2>Agora na loja</h2>
      <ul className="lista lista--links" aria-label="Agora na loja">
        <li className="lista__item">
          <Link to="/caixa"><strong>{agora.caixaAberto ? 'Caixa aberto' : 'Caixa fechado'}</strong>
            <small>{agora.dinheiroEsperado !== null ? `${formatarMoeda(agora.dinheiroEsperado)} em dinheiro na gaveta` : 'abra o caixa para vender no balcão'}</small>
          </Link>
        </li>
        <li className="lista__item">
          <Link to="/pedidos"><strong>{plural(agora.entregasEmAndamento, 'entrega em andamento', 'entregas em andamento')}</strong>
            <small>{plural(agora.retiradasHoje, 'reserva para retirar hoje', 'reservas para retirar hoje')}</small>
          </Link>
        </li>
        <li className="lista__item">
          <Link to="/estoque"><strong>{plural(agora.reposicao.length, 'produto para repor', 'produtos para repor')}</strong>
            {agora.reposicao.length > 0 && (
              <small>{agora.reposicao.slice(0, 3).map((i) => `${i.nome} (${formatarQuantidade(i.saldo, i.tipoVenda)})`).join(', ')}
                {agora.reposicao.length > 3 && ` e mais ${agora.reposicao.length - 3}`}</small>
            )}
          </Link>
        </li>
        <li className="lista__item">
          <Link to="/retencao"><strong>{plural(agora.clientesSumidos, 'cliente sumido', 'clientes sumidos')}</strong>
            <small>{plural(agora.vacinasVencendo, 'vacina vencida ou vencendo em 7 dias', 'vacinas vencidas ou vencendo em 7 dias')}
              {agora.mensagensComFalha > 0 && ` · ${plural(agora.mensagensComFalha, 'mensagem não chegou', 'mensagens não chegaram')}`}</small>
          </Link>
        </li>
      </ul>
    </div>
  );
}

function Margens({ dados }: { dados: DadosPainel }) {
  const { margemProdutos: p, exames: e } = dados;
  return (
    <div className="secao">
      <h2>Margem</h2>
      <div className="tabela-rolavel">
        <table className="tabela" aria-label="Margem">
          <thead><tr><th></th><th>Vendido</th><th>Custo</th><th>Margem</th></tr></thead>
          <tbody>
            <tr><td>Produtos (estimada)</td><td>{formatarMoeda(p.vendido)}</td><td>{formatarMoeda(p.custo)}</td><td><strong>{formatarMoeda(p.margem)}</strong></td></tr>
            <tr><td><Link to="/exames">Exames terceirizados</Link></td><td>{formatarMoeda(e.cobrado)}</td><td>{formatarMoeda(e.custo)}</td><td><strong>{formatarMoeda(e.margem)}</strong></td></tr>
          </tbody>
        </table>
      </div>
      <p className="campo__dica">Produtos pelo custo médio das entradas no estoque.
        {p.semCusto > 0 && ` ${plural(p.semCusto, 'produto vendido ficou de fora', 'produtos vendidos ficaram de fora')}: a entrada não informou o custo.`}</p>
    </div>
  );
}

export default function Painel() {
  const [dias, setDias] = useState(30);
  const [dados, setDados] = useState<DadosPainel | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    let ativo = true;
    buscarPainel(haDias(dias - 1), haDias(0))
      .then((p) => {
        if (!ativo) return;
        setDados(p);
        setErro('');
      })
      .catch((e) => ativo && setErro(mensagemDeErro(e)));
    return () => {
      ativo = false; // trocou de período antes da resposta: a antiga não pode sobrescrever a nova
    };
  }, [dias]);

  return (
    <section className="container pagina">
      <h1>Painel</h1>
      <div className="filtros" role="group" aria-label="Período">
        {PERIODOS.map((p) => (
          <button key={p.dias} type="button" aria-pressed={dias === p.dias} onClick={() => setDias(p.dias)}>{p.nome}</button>
        ))}
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {!dados && !erro && <p aria-live="polite">Carregando…</p>}
      {dados && (
        <>
          <dl className="numeros">
            <div className="numeros__principal">
              <dt>Faturamento</dt>
              <dd>{formatarMoeda(dados.faturamento)}</dd>
              <dd className="numeros__nota">{comparar(dados.faturamento, dados.faturamentoAnterior)}</dd>
            </div>
            <div><dt>Vendas</dt><dd>{dados.vendas}</dd></div>
            <div><dt>Valor médio</dt><dd>{formatarMoeda(dados.ticketMedio)}</dd></div>
            <div><dt>Taxas de cartão</dt><dd>{formatarMoeda(dados.taxas)}</dd></div>
            <div><dt>Depois das taxas</dt><dd>{formatarMoeda(dados.liquido)}</dd></div>
          </dl>
          {dados.porDia.length > 1 && dados.faturamento > 0 && <GraficoVendas dias={dados.porDia} />}
          <Atencao agora={dados.agora} />
          {dados.vendas === 0 ? <p className="pagina__sub" style={{ marginTop: 24 }}>Nenhuma venda neste período ainda.</p> : (
            <>
              <div className="secao">
                <h2>Mais vendidos</h2>
                <div className="tabela-rolavel">
                  <table className="tabela" aria-label="Mais vendidos">
                    <thead><tr><th>Produto</th><th>Quantidade</th><th>Vendido</th><th>Margem</th></tr></thead>
                    <tbody>
                      {dados.produtos.map((p) => (
                        <tr key={p.produtoId}>
                          <td><Link to={`/estoque/${p.produtoId}`}>{p.nome}</Link></td><td>{formatarQuantidade(p.quantidade, p.tipoVenda)}</td>
                          <td>{formatarMoeda(p.total)}</td><td>{p.margem === null ? 'sem custo' : formatarMoeda(p.margem)}</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
              <div className="secao">
                <h2>De onde veio</h2>
                <ul className="lista" aria-label="Vendas por origem">
                  {dados.porOrigem.map((o) => (
                    <li key={o.origem} className="lista__item">
                      <div><strong>{NOME_ORIGEM[o.origem]}</strong><small>{plural(o.quantidade, 'venda', 'vendas')}</small></div>
                      <span className="saldo">{formatarMoeda(o.total)}</span>
                    </li>
                  ))}
                </ul>
              </div>
            </>
          )}
          <Margens dados={dados} />
          <p style={{ marginTop: 28 }}><Link to="/area-entrega">Onde a loja entrega</Link></p>
        </>
      )}
    </section>
  );
}
