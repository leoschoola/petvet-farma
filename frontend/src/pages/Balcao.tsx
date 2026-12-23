import { useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { caixaAtual, produtoPorCodigo, registrarVenda } from '../api/balcao';
import { buscarProduto, buscarProdutos } from '../api/catalogo';
import { receitasDoCliente } from '../api/clinica';
import { buscarClientes } from '../api/clientes';
import { ErroApi, mensagemDeErro } from '../api/config';
import {
  NOME_FORMA, type Caixa, type ClienteResumo, type FormaPagamento, type Produto, type ReceitaBalcao,
  type TipoDesconto, type Venda,
} from '../api/tipos';
import AbrirCaixa from '../components/Balcao/AbrirCaixa';
import Modal from '../components/Modal';
import FotoProduto from '../components/Produto/FotoProduto';
import { useAuth } from '../context/AuthContext';
import { formatarCpf, formatarDia, formatarMoeda, formatarPreco, formatarQuantidade, lerDecimal, paraUnidadeBase } from '../utils/formatacao';
import { calcularVenda, ErroCalculo, LIMITE_DESCONTO_FUNCIONARIO, paraReais, passaDoLimite, totalDoItemCentavos } from '../utils/venda';
import '../styles/estoque.css';
import '../styles/balcao.css';

interface LinhaCarrinho {
  produto: Produto;
  /** Como a pessoa digitou: unidades, ou kg no granel. */
  quantidade: string;
  receitaConferida: boolean;
  /** Veio da receita da veterinária: a API confere produto, quantidade e tutor. */
  receita?: ReceitaBalcao;
}

const FORMAS: FormaPagamento[] = ['DINHEIRO', 'PIX', 'DEBITO', 'CREDITO'];
const pareceCodigo = (t: string) => /^\d{8,14}$/.test(t);
const hoje = () => new Date().toLocaleDateString('sv-SE');

export default function Balcao() {
  const { usuario } = useAuth();
  const [caixa, setCaixa] = useState<Caixa | null | undefined>(undefined);
  const [erroCaixa, setErroCaixa] = useState('');

  const [busca, setBusca] = useState('');
  const [resultados, setResultados] = useState<Produto[]>([]);
  const [erroBusca, setErroBusca] = useState('');
  const [carrinho, setCarrinho] = useState<LinhaCarrinho[]>([]);

  const [buscaCliente, setBuscaCliente] = useState('');
  const [clientes, setClientes] = useState<ClienteResumo[]>([]);
  const [cliente, setCliente] = useState<ClienteResumo | null>(null);

  const [receitas, setReceitas] = useState<ReceitaBalcao[]>([]);

  const [tipoDesconto, setTipoDesconto] = useState<TipoDesconto>('VALOR');
  const [desconto, setDesconto] = useState('');
  const [forma, setForma] = useState<FormaPagamento>('DINHEIRO');
  const [parcelas, setParcelas] = useState(1);
  const [recebido, setRecebido] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [comprovante, setComprovante] = useState<Venda | null>(null);
  const campoBusca = useRef<HTMLInputElement>(null);

  useEffect(() => {
    caixaAtual().then(setCaixa).catch((e) => setErroCaixa(mensagemDeErro(e)));
  }, []);

  // Busca por nome com espera de 250 ms (não dispara uma requisição por tecla).
  useEffect(() => {
    const termo = busca.trim();
    // Termo curto ou código: nada a buscar (a lista some no render, sem setState aqui).
    if (termo.length < 2 || pareceCodigo(termo)) return;
    let ativo = true;
    const timer = setTimeout(() => {
      buscarProdutos(termo).then((l) => ativo && setResultados(l.slice(0, 8))).catch(() => ativo && setResultados([]));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [busca]);

  const termoCliente = buscaCliente.replace(/\D/g, '').length >= 3 ? buscaCliente.replace(/\D/g, '') : buscaCliente.trim();
  const buscandoCliente = !cliente && termoCliente.length >= 3;
  const termoProduto = busca.trim();
  const buscandoProduto = termoProduto.length >= 2 && !pareceCodigo(termoProduto);
  const resultadosVisiveis = buscandoProduto ? resultados : [];
  const clientesVisiveis = buscandoCliente ? clientes : [];

  useEffect(() => {
    const termo = termoCliente;
    if (!buscandoCliente) return;
    let ativo = true;
    const timer = setTimeout(() => {
      buscarClientes(termo).then((l) => ativo && setClientes(l.slice(0, 5))).catch(() => ativo && setClientes([]));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [termoCliente, buscandoCliente]);

  // Escolheu o cliente: mostra o que a veterinária receitou para os pets dele.
  const clienteId = cliente?.id ?? null;
  useEffect(() => {
    if (clienteId === null) return;
    let ativo = true;
    receitasDoCliente(clienteId).then((l) => ativo && setReceitas(l)).catch(() => ativo && setReceitas([]));
    return () => {
      ativo = false;
    };
  }, [clienteId]);
  const receitasVisiveis = clienteId === null ? [] : receitas.filter((r) => !r.vendida);

  async function adicionarReceita(r: ReceitaBalcao) {
    setErroBusca('');
    // Cada linha da venda leva uma receita só. Trocar a linha em silêncio perderia o que já estava lá.
    const naVenda = carrinho.find((l) => l.produto.id === r.produtoId);
    if (naVenda) {
      setErroBusca(naVenda.receita
        ? `${r.produto} já está na venda com outra receita. Finalize esta venda e use a segunda receita na próxima.`
        : `${r.produto} já está na venda sem a receita. Tire a linha e adicione pela receita.`);
      return;
    }
    try {
      const produto = await buscarProduto(r.produtoId);
      const quantidade = produto.tipoVenda === 'GRANEL' ? String(r.quantidade / 1000).replace('.', ',') : String(r.quantidade);
      setCarrinho((atual) => (atual.some((l) => l.produto.id === produto.id) ? atual
        : [...atual, { produto, quantidade, receitaConferida: true, receita: r }]));
    } catch (falha) {
      setErroBusca(mensagemDeErro(falha));
    }
  }

  /** Trocar de cliente solta as receitas do anterior: elas só valem para o tutor do pet. */
  function trocarCliente() {
    setCliente(null);
    setBuscaCliente('');
    setReceitas([]);
    setCarrinho((c) => c.filter((l) => !l.receita));
  }

  function adicionar(produto: Produto) {
    setErroBusca('');
    setCarrinho((atual) => {
      const existente = atual.find((l) => l.produto.id === produto.id);
      if (existente) {
        // Unidade: passar de novo no leitor soma 1. Granel: a pessoa ajusta o peso na linha.
        if (produto.tipoVenda === 'GRANEL') return atual;
        return atual.map((l) => (l === existente ? { ...l, quantidade: String((Number(l.quantidade) || 0) + 1) } : l));
      }
      return [...atual, { produto, quantidade: produto.tipoVenda === 'GRANEL' ? '' : '1', receitaConferida: false }];
    });
    setBusca('');
    setResultados([]);
    campoBusca.current?.focus();
  }

  async function lerCodigo(e: FormEvent) {
    e.preventDefault();
    const termo = busca.trim();
    if (pareceCodigo(termo)) {
      try {
        adicionar(await produtoPorCodigo(termo));
      } catch (falha) {
        setErroBusca(falha instanceof ErroApi && falha.status === 404 ? 'Nenhum produto com esse código.' : mensagemDeErro(falha));
      }
    } else if (resultadosVisiveis.length === 1) {
      adicionar(resultadosVisiveis[0]);
    }
  }

  const linhas = carrinho.map((l) => {
    const base = paraUnidadeBase(l.quantidade, l.produto.tipoVenda);
    return { ...l, base, centavos: base === null ? null : totalDoItemCentavos(l.produto.preco, base, l.produto.tipoVenda) };
  });

  // Prévia dos totais com a mesma conta da API (sem a taxa do cartão, que é só do dono).
  const previa = useMemo(() => {
    const totais = linhas.map((l) => l.centavos ?? 0);
    const valorDesconto = desconto.trim() ? lerDecimal(desconto) : null;
    const valorRecebido = forma === 'DINHEIRO' && recebido.trim() ? lerDecimal(recebido) : null;
    try {
      return { r: calcularVenda(totais, valorDesconto ? tipoDesconto : null, valorDesconto, forma === 'DINHEIRO' && valorRecebido === null ? 'PIX' : forma, valorRecebido, 0), aviso: '' };
    } catch (e) {
      return { r: null, aviso: e instanceof ErroCalculo ? e.message : '' };
    }
  }, [linhas, desconto, tipoDesconto, forma, recebido]);

  const descontoAlto = usuario?.perfil !== 'DONO' && previa.r !== null && previa.r.desconto > 0
    && passaDoLimite(previa.r.subtotal, previa.r.desconto);

  async function finalizar() {
    if (enviando) return; // duplo clique não registra duas vendas
    setErro('');
    if (carrinho.length === 0) return setErro('Passe pelo menos um produto.');
    const invalida = linhas.find((l) => l.base === null);
    if (invalida) {
      return setErro(invalida.produto.tipoVenda === 'GRANEL'
        ? `Informe o peso de ${invalida.produto.nome} em kg, por exemplo 0,5.`
        : `Quantidade inválida em ${invalida.produto.nome}.`);
    }
    const valorDesconto = desconto.trim() ? lerDecimal(desconto) : null;
    const valorRecebido = forma === 'DINHEIRO' ? (recebido.trim() ? lerDecimal(recebido) : null) : null;
    setEnviando(true);
    try {
      const venda = await registrarVenda({
        clienteId: cliente?.id ?? null,
        itens: linhas.map((l) => ({ produtoId: l.produto.id, quantidade: l.base as number, receitaConferida: l.receitaConferida,
          prescricaoItemId: l.receita?.prescricaoItemId ?? null })),
        descontoTipo: valorDesconto ? tipoDesconto : null,
        descontoValor: valorDesconto,
        formaPagamento: forma,
        parcelas: forma === 'CREDITO' ? parcelas : null,
        valorRecebido,
      });
      setComprovante(venda);
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  function novaVenda() {
    setComprovante(null);
    setCarrinho([]);
    setCliente(null);
    setReceitas([]);
    setBuscaCliente('');
    setDesconto('');
    setRecebido('');
    setForma('DINHEIRO');
    setParcelas(1);
    setErro('');
    campoBusca.current?.focus();
  }

  if (caixa === undefined) {
    return (
      <section className="container pagina">
        <h1>Balcão</h1>
        {erroCaixa ? <p role="alert" className="alerta">{erroCaixa}</p> : <p aria-live="polite">Carregando…</p>}
      </section>
    );
  }

  if (caixa === null) {
    return (
      <section className="container pagina">
        <h1>Balcão</h1>
        <AbrirCaixa onAberto={setCaixa} />
      </section>
    );
  }

  if (new Date(caixa.abertoEm).toLocaleDateString('sv-SE') !== hoje()) {
    return (
      <section className="container pagina">
        <h1>Balcão</h1>
        <p role="alert" className="alerta">O caixa de ontem ainda está aberto. Feche-o antes de vender hoje.</p>
        <Link to="/caixa" className="botao">Ir para o caixa</Link>
      </section>
    );
  }

  return (
    <section className="container pagina balcao">
      <div className="cabecalho-secao">
        <h1>Balcão</h1>
        <Link to="/caixa" className="botao botao--contorno">Caixa</Link>
      </div>

      <div className="balcao__colunas">
        <div>
          <form onSubmit={lerCodigo} className="campo" role="search">
            <label htmlFor="busca-balcao">Código de barras ou nome</label>
            <input id="busca-balcao" ref={campoBusca} type="search" autoComplete="off" autoFocus value={busca}
              onChange={(e) => setBusca(e.target.value)} placeholder="Passe o leitor ou digite" />
          </form>
          {erroBusca && <p role="alert" className="alerta">{erroBusca}</p>}
          {resultadosVisiveis.length > 0 && (
            <ul className="resultados" aria-label="Resultados da busca">
              {resultadosVisiveis.map((p) => (
                <li key={p.id}>
                  <button type="button" onClick={() => adicionar(p)} disabled={!p.disponivel}>
                    <FotoProduto produto={p} />
                    <span>
                      <strong>{p.nome}</strong>
                      <small>{formatarPreco(p.preco, p.tipoVenda)}{p.disponivel ? '' : ' · esgotado'}</small>
                    </span>
                  </button>
                </li>
              ))}
            </ul>
          )}

          <h2 className="balcao__titulo">Itens</h2>
          {carrinho.length === 0 ? (
            <p className="pagina__sub">Nenhum item ainda.</p>
          ) : (
            <ul className="carrinho" aria-label="Itens da venda">
              {linhas.map((l, i) => (
                <li key={l.produto.id}>
                  <div className="carrinho__produto">
                    <FotoProduto produto={l.produto} />
                    <span>
                      <strong>{l.produto.nome}</strong>
                      <small>{formatarPreco(l.produto.preco, l.produto.tipoVenda)}</small>
                    </span>
                  </div>
                  <div className="carrinho__qtd">
                    <label htmlFor={`qtd-${l.produto.id}`}>{l.produto.tipoVenda === 'GRANEL' ? 'Peso (kg)' : 'Qtd.'}</label>
                    <input id={`qtd-${l.produto.id}`} inputMode="decimal" value={l.quantidade}
                      onChange={(e) => setCarrinho((c) => c.map((x, j) => (j === i ? { ...x, quantidade: e.target.value } : x)))} />
                    {l.produto.tipoVenda === 'GRANEL' && l.base !== null && <small>{formatarQuantidade(l.base, 'GRANEL')}</small>}
                  </div>
                  <strong className="carrinho__total">{l.centavos === null ? '—' : formatarMoeda(paraReais(l.centavos))}</strong>
                  <button type="button" className="botao botao--texto" aria-label={`Tirar ${l.produto.nome}`}
                    onClick={() => setCarrinho((c) => c.filter((_, j) => j !== i))}>Tirar</button>
                  {l.receita && <p className="campo__dica carrinho__receita">Receita de {l.receita.veterinaria} para {l.receita.pet}: {l.receita.posologia}</p>}
                  {!l.receita && l.produto.controlado && (
                    <p className="campo__erro carrinho__receita">Controlado: escolha o cliente e use a receita da veterinária.</p>
                  )}
                  {!l.receita && !l.produto.controlado && l.produto.exigeReceita && (
                    <label className="checkbox carrinho__receita">
                      <input type="checkbox" checked={l.receitaConferida}
                        onChange={(e) => setCarrinho((c) => c.map((x, j) => (j === i ? { ...x, receitaConferida: e.target.checked } : x)))} />
                      Conferi a receita
                    </label>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>

        <div className="balcao__pagamento">
          <div className="campo">
            <label htmlFor="cliente">Cliente (opcional)</label>
            {cliente ? (
              <p className="cliente-escolhido">
                <span><strong>{cliente.nome}</strong> <small>{formatarCpf(cliente.cpf)}</small></span>
                <button type="button" className="botao botao--texto" onClick={trocarCliente}>Trocar</button>
              </p>
            ) : (
              <>
                <input id="cliente" value={buscaCliente} onChange={(e) => setBuscaCliente(e.target.value)} autoComplete="off"
                  placeholder="CPF ou nome" />
                {clientesVisiveis.length > 0 && (
                  <ul className="resultados resultados--clientes" aria-label="Clientes encontrados">
                    {clientesVisiveis.map((c) => (
                      <li key={c.id}>
                        <button type="button" onClick={() => setCliente(c)}>
                          <span><strong>{c.nome}</strong><small>{formatarCpf(c.cpf)}</small></span>
                        </button>
                      </li>
                    ))}
                  </ul>
                )}
              </>
            )}
          </div>

          {receitasVisiveis.length > 0 && (
            <section className="receitas" aria-label="Receitas da veterinária">
              <h2>Receitas da veterinária</h2>
              <ul>
                {receitasVisiveis.map((r) => {
                  const naVenda = carrinho.some((l) => l.receita?.prescricaoItemId === r.prescricaoItemId);
                  return (
                    <li key={r.prescricaoItemId}>
                      <span>
                        <strong>{formatarQuantidade(r.quantidade, r.tipoVenda)} {r.produto}</strong>
                        <small>{r.pet} · {r.veterinaria} · {formatarDia(r.emitidaEm)}</small>
                        <small>{r.posologia}{r.numeroNotificacao ? ` · notificação ${r.numeroNotificacao}` : ''}</small>
                      </span>
                      <button type="button" className="botao botao--contorno" disabled={naVenda} onClick={() => adicionarReceita(r)}
                        aria-label={`Adicionar ${r.produto} da receita`}>{naVenda ? 'Na venda' : 'Adicionar'}</button>
                    </li>
                  );
                })}
              </ul>
            </section>
          )}

          <fieldset className="campo desconto">
            <legend>Desconto</legend>
            <div className="desconto__linha">
              <div className="alternar" role="group" aria-label="Tipo de desconto">
                <button type="button" aria-pressed={tipoDesconto === 'VALOR'} onClick={() => setTipoDesconto('VALOR')}>R$</button>
                <button type="button" aria-pressed={tipoDesconto === 'PERCENTUAL'} onClick={() => setTipoDesconto('PERCENTUAL')}>%</button>
              </div>
              <input aria-label="Valor do desconto" inputMode="decimal" value={desconto} onChange={(e) => setDesconto(e.target.value)}
                placeholder="0" />
            </div>
            {descontoAlto && <p className="campo__erro">Acima de {LIMITE_DESCONTO_FUNCIONARIO}% só com o dono.</p>}
          </fieldset>

          <fieldset className="escolha campo">
            <legend>Pagamento</legend>
            {FORMAS.map((f) => (
              <label key={f}>
                <input type="radio" name="forma" checked={forma === f} onChange={() => setForma(f)} />
                {NOME_FORMA[f]}
              </label>
            ))}
          </fieldset>
          {forma === 'CREDITO' && (
            <div className="campo">
              <label htmlFor="parcelas">Parcelas</label>
              <select id="parcelas" value={parcelas} onChange={(e) => setParcelas(Number(e.target.value))}>
                {Array.from({ length: 12 }, (_, i) => i + 1).map((n) => (
                  <option key={n} value={n}>{n}x{previa.r ? ` de ${formatarMoeda(paraReais(Math.ceil(previa.r.total / n)))}` : ''}</option>
                ))}
              </select>
            </div>
          )}
          {forma === 'DINHEIRO' && (
            <div className="campo">
              <label htmlFor="recebido">Valor recebido (R$)</label>
              <input id="recebido" inputMode="decimal" value={recebido} onChange={(e) => setRecebido(e.target.value)} placeholder="0,00" />
            </div>
          )}

          <dl className="totais" aria-label="Totais">
            <div><dt>Subtotal</dt><dd>{formatarMoeda(paraReais(previa.r?.subtotal ?? linhas.reduce((s, l) => s + (l.centavos ?? 0), 0)))}</dd></div>
            {previa.r && previa.r.desconto > 0 && <div><dt>Desconto</dt><dd>− {formatarMoeda(paraReais(previa.r.desconto))}</dd></div>}
            <div className="totais__total"><dt>Total</dt><dd>{previa.r ? formatarMoeda(paraReais(previa.r.total)) : '—'}</dd></div>
            {previa.r?.troco != null && <div className="totais__troco"><dt>Troco</dt><dd>{formatarMoeda(paraReais(previa.r.troco))}</dd></div>}
          </dl>
          {previa.aviso && carrinho.length > 0 && <p className="campo__erro">{previa.aviso.charAt(0).toUpperCase() + previa.aviso.slice(1)}.</p>}
          {erro && <p role="alert" className="alerta">{erro}</p>}
          <button type="button" className="botao botao--grande" onClick={finalizar} disabled={enviando}>
            {enviando ? 'Registrando…' : 'Finalizar venda'}
          </button>
        </div>
      </div>

      <Modal titulo="Venda registrada" aberto={comprovante !== null} onFechar={novaVenda}>
        {comprovante && (
          <div className="comprovante">
            <p className="pagina__sub">Venda nº {comprovante.id}{comprovante.cliente ? ` · ${comprovante.cliente}` : ''}</p>
            <ul aria-label="Itens do comprovante">
              {comprovante.itens.map((i) => (
                <li key={i.produtoId}>
                  <span>{formatarQuantidade(i.quantidade, i.tipoVenda)} {i.nome}</span>
                  <span>{formatarMoeda(i.total)}</span>
                </li>
              ))}
            </ul>
            <dl className="totais">
              {comprovante.desconto > 0 && <div><dt>Desconto</dt><dd>− {formatarMoeda(comprovante.desconto)}</dd></div>}
              <div className="totais__total"><dt>Total</dt><dd>{formatarMoeda(comprovante.total)}</dd></div>
              <div><dt>Pagamento</dt><dd>{NOME_FORMA[comprovante.formaPagamento]}{comprovante.parcelas > 1 ? ` em ${comprovante.parcelas}x` : ''}</dd></div>
              {comprovante.troco !== null && <div className="totais__troco"><dt>Troco</dt><dd>{formatarMoeda(comprovante.troco)}</dd></div>}
              {comprovante.taxaValor !== null && <div><dt>Taxa da maquininha</dt><dd>{formatarMoeda(comprovante.taxaValor)}</dd></div>}
            </dl>
            <button type="button" className="botao" onClick={novaVenda}>Nova venda</button>
          </div>
        )}
      </Modal>
    </section>
  );
}
