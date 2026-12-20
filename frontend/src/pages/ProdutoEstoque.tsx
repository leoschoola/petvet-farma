import { useCallback, useEffect, useState, type ChangeEvent, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { atualizarProduto, cadastrarProduto, detalharEstoque, enviarImagem, registrarBaixa, registrarEntrada } from '../api/catalogo';
import { mensagemDeErro } from '../api/config';
import { NOME_MOVIMENTACAO, type EstoqueProduto, type Produto, type ProdutoPedido } from '../api/tipos';
import Modal from '../components/Modal';
import FormProduto from '../components/Produto/FormProduto';
import FotoProduto from '../components/Produto/FotoProduto';
import { useAuth } from '../context/AuthContext';
import { formatarData, formatarMoeda, formatarPreco, formatarQuantidade, paraUnidadeBase } from '../utils/formatacao';
import '../styles/estoque.css';

/** Tela "Novo produto": só o formulário; depois de salvar vai para a ficha do produto. */
export function NovoProduto() {
  const navegar = useNavigate();
  async function salvar(pedido: ProdutoPedido) {
    const criado = await cadastrarProduto(pedido);
    navegar(`/estoque/${criado.id}`, { replace: true });
  }
  return (
    <section className="container pagina">
      <p><Link to="/estoque">← Estoque</Link></p>
      <h1>Novo produto</h1>
      <p className="pagina__sub">Depois de salvar, dê a entrada da primeira compra e envie a foto.</p>
      <FormProduto onSalvar={salvar} />
    </section>
  );
}

const unidadeDigitada = (p: Produto) => (p.tipoVenda === 'GRANEL' ? 'kg' : 'unidades');

function FormEntrada({ produto, onFeito }: { produto: Produto; onFeito: (e: EstoqueProduto) => void }) {
  const [ajuste, setAjuste] = useState(false);
  const [quantidade, setQuantidade] = useState('');
  const [lote, setLote] = useState('');
  const [validade, setValidade] = useState('');
  const [custo, setCusto] = useState('');
  const [motivo, setMotivo] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    const base = paraUnidadeBase(quantidade, produto.tipoVenda);
    if (base === null) return setErro(produto.tipoVenda === 'GRANEL' ? 'Quantidade em kg, por exemplo 15 ou 2,5.' : 'Quantidade em unidades inteiras.');
    const custoNumero = custo.trim() ? Number(custo.replace(/\./g, '').replace(',', '.')) : null;
    if (custoNumero !== null && (!Number.isFinite(custoNumero) || custoNumero < 0)) return setErro('Custo inválido.');
    setEnviando(true);
    try {
      onFeito(await registrarEntrada({
        produtoId: produto.id, tipo: ajuste ? 'AJUSTE_POSITIVO' : 'ENTRADA', quantidade: base,
        lote: lote.trim() || null, validade: validade || null, custoUnitario: custoNumero, motivo: motivo.trim() || null,
      }));
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar}>
      <label className="checkbox">
        <input type="checkbox" checked={ajuste} onChange={(e) => setAjuste(e.target.checked)} />
        É ajuste de contagem (não é compra)
      </label>
      <div className="campo">
        <label htmlFor="e-qtd">Quantidade ({unidadeDigitada(produto)})</label>
        <input id="e-qtd" inputMode="decimal" value={quantidade} onChange={(e) => setQuantidade(e.target.value)} required />
        {produto.tipoVenda === 'GRANEL' && paraUnidadeBase(quantidade, 'GRANEL') !== null && (
          <p className="campo__dica">= {paraUnidadeBase(quantidade, 'GRANEL')} g</p>
        )}
      </div>
      {produto.controlaValidade && (
        <div className="linha-campos">
          <div className="campo">
            <label htmlFor="e-lote">Lote</label>
            <input id="e-lote" value={lote} onChange={(e) => setLote(e.target.value)} required maxLength={40} />
          </div>
          <div className="campo">
            <label htmlFor="e-validade">Validade</label>
            <input id="e-validade" type="date" value={validade} onChange={(e) => setValidade(e.target.value)} required />
          </div>
        </div>
      )}
      {!ajuste && (
        <div className="campo">
          <label htmlFor="e-custo">Custo por {produto.tipoVenda === 'GRANEL' ? 'grama' : 'unidade'} (R$, opcional)</label>
          <input id="e-custo" inputMode="decimal" value={custo} onChange={(e) => setCusto(e.target.value)} />
        </div>
      )}
      <div className="campo">
        <label htmlFor="e-motivo">{ajuste ? 'Motivo do ajuste' : 'Observação (opcional)'}</label>
        <input id="e-motivo" value={motivo} onChange={(e) => setMotivo(e.target.value)} required={ajuste} maxLength={200} />
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={enviando}>{enviando ? 'Registrando…' : 'Registrar entrada'}</button>
    </form>
  );
}

function FormBaixa({ estoque, onFeito }: { estoque: EstoqueProduto; onFeito: (e: EstoqueProduto) => void }) {
  const { produto } = estoque;
  const [tipo, setTipo] = useState<'PERDA' | 'AJUSTE_NEGATIVO'>('PERDA');
  const [quantidade, setQuantidade] = useState('');
  const [loteId, setLoteId] = useState<number | ''>('');
  const [motivo, setMotivo] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const lotesComSaldo = estoque.lotes.filter((l) => l.quantidade > 0);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    const base = paraUnidadeBase(quantidade, produto.tipoVenda);
    if (base === null) return setErro(produto.tipoVenda === 'GRANEL' ? 'Quantidade em kg, por exemplo 0,5.' : 'Quantidade em unidades inteiras.');
    setEnviando(true);
    try {
      onFeito(await registrarBaixa({ produtoId: produto.id, quantidade: base, tipo, loteId: loteId === '' ? null : loteId, motivo: motivo.trim() }));
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar}>
      <fieldset className="escolha campo">
        <legend>Tipo</legend>
        <label><input type="radio" name="tipoBaixa" checked={tipo === 'PERDA'} onChange={() => setTipo('PERDA')} /> Perda (venceu, quebrou)</label>
        <label><input type="radio" name="tipoBaixa" checked={tipo === 'AJUSTE_NEGATIVO'} onChange={() => setTipo('AJUSTE_NEGATIVO')} /> Ajuste de contagem</label>
      </fieldset>
      <div className="campo">
        <label htmlFor="b-qtd">Quantidade ({unidadeDigitada(produto)})</label>
        <input id="b-qtd" inputMode="decimal" value={quantidade} onChange={(e) => setQuantidade(e.target.value)} required />
      </div>
      {lotesComSaldo.length > 1 && (
        <div className="campo">
          <label htmlFor="b-lote">De qual lote</label>
          <select id="b-lote" value={loteId} onChange={(e) => setLoteId(e.target.value ? Number(e.target.value) : '')}>
            <option value="">Automático (o que vence primeiro)</option>
            {lotesComSaldo.map((l) => (
              <option key={l.id} value={l.id}>
                {l.codigo}{l.validade ? `, validade ${formatarData(l.validade)}` : ''} ({formatarQuantidade(l.quantidade, produto.tipoVenda)})
              </option>
            ))}
          </select>
        </div>
      )}
      <div className="campo">
        <label htmlFor="b-motivo">Motivo</label>
        <input id="b-motivo" value={motivo} onChange={(e) => setMotivo(e.target.value)} required maxLength={200} />
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={enviando}>{enviando ? 'Registrando…' : 'Registrar baixa'}</button>
    </form>
  );
}

/** Ficha do produto no estoque: dados, foto, saldo por lote e o extrato de movimentações. */
export default function ProdutoEstoque() {
  const { id } = useParams();
  const produtoId = Number(id);
  const { usuario } = useAuth();
  const podeMovimentar = usuario?.perfil === 'DONO' || usuario?.perfil === 'FUNCIONARIO';
  const [estoque, setEstoque] = useState<EstoqueProduto | null>(null);
  const [erro, setErro] = useState('');
  const [aviso, setAviso] = useState('');
  const [modal, setModal] = useState<'entrada' | 'baixa' | 'editar' | null>(null);
  const [versaoFoto, setVersaoFoto] = useState('');

  const carregar = useCallback(() => {
    detalharEstoque(produtoId).then(setEstoque).catch((e) => setErro(mensagemDeErro(e)));
  }, [produtoId]);

  useEffect(carregar, [carregar]);

  function concluir(novo: EstoqueProduto, texto: string) {
    setEstoque(novo);
    setModal(null);
    setAviso(texto);
  }

  async function salvarEdicao(pedido: ProdutoPedido) {
    await atualizarProduto(produtoId, pedido);
    setModal(null);
    setAviso('Produto atualizado.');
    carregar();
  }

  async function trocarFoto(e: ChangeEvent<HTMLInputElement>) {
    const arquivo = e.target.files?.[0];
    e.target.value = '';
    if (!arquivo) return;
    setErro('');
    try {
      await enviarImagem(produtoId, arquivo);
      setVersaoFoto(String(Date.now()));
      setAviso('Foto atualizada.');
      carregar();
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    }
  }

  if (!estoque) {
    return (
      <section className="container pagina">
        <p><Link to="/estoque">← Estoque</Link></p>
        {erro ? <p role="alert" className="alerta">{erro}</p> : <p aria-live="polite">Carregando…</p>}
      </section>
    );
  }

  const { produto } = estoque;
  return (
    <section className="container pagina">
      <p><Link to="/estoque">← Estoque</Link></p>
      <div className="detalhe-produto">
        <div>
          <FotoProduto key={versaoFoto} produto={produto} versao={versaoFoto} />
          {podeMovimentar && (
            <label className="botao botao--contorno" style={{ marginTop: 8, width: '100%' }}>
              {produto.temImagem ? 'Trocar foto' : 'Enviar foto'}
              <input type="file" accept="image/jpeg,image/png,image/webp" onChange={trocarFoto} hidden />
            </label>
          )}
        </div>
        <div>
          <h1>{produto.nome}</h1>
          <p className="pagina__sub">
            {produto.categoria.nome} · {formatarPreco(produto.preco, produto.tipoVenda)}
            {produto.codigoBarras ? ` · ${produto.codigoBarras}` : ''}
          </p>
          <p>
            {produto.exigeReceita && <span className="selo selo--receita">Exige receita</span>}{' '}
            {!produto.ativo && <span className="selo selo--off">inativo</span>}
          </p>
          <p className="saldo" aria-label="Saldo">
            Saldo: <strong>{formatarQuantidade(estoque.saldo, produto.tipoVenda)}</strong>
            <small> (mínimo {formatarQuantidade(produto.estoqueMinimo, produto.tipoVenda)})</small>
          </p>
          {podeMovimentar && (
            <div className="acoes">
              <button type="button" className="botao" onClick={() => setModal('entrada')}>Entrada</button>
              <button type="button" className="botao botao--contorno" onClick={() => setModal('baixa')} disabled={estoque.saldo <= 0}>Baixa</button>
              <button type="button" className="botao botao--texto" onClick={() => setModal('editar')}>Editar</button>
            </div>
          )}
        </div>
      </div>
      {aviso && <p role="status" className="sucesso">{aviso}</p>}
      {erro && <p role="alert" className="alerta">{erro}</p>}

      {estoque.lotes.length > 0 && (
        <section aria-labelledby="t-lotes">
          <h2 id="t-lotes">Lotes</h2>
          <ul className="tabela-estoque" aria-label="Lotes">
            {estoque.lotes.map((l) => (
              <li key={l.id}>
                <div>
                  <span><strong>{l.codigo === 'SEM-LOTE' ? 'Sem lote' : l.codigo}</strong></span>
                  <span className="saldo">{formatarQuantidade(l.quantidade, produto.tipoVenda)}</span>
                  <small>{l.validade ? `validade ${formatarData(l.validade)}` : 'sem validade'}</small>
                </div>
              </li>
            ))}
          </ul>
        </section>
      )}

      <section aria-labelledby="t-historico">
        <h2 id="t-historico">Movimentações</h2>
        {estoque.movimentacoes.length === 0 ? (
          <p className="pagina__sub">Nenhuma movimentação ainda.</p>
        ) : (
          <ul className="historico" aria-label="Movimentações">
            {estoque.movimentacoes.map((m) => (
              <li key={m.id}>
                <span className={m.quantidade > 0 ? 'positivo' : 'negativo'}>
                  {m.quantidade > 0 ? '+' : ''}{formatarQuantidade(m.quantidade, produto.tipoVenda)}
                </span>{' '}
                <strong>{NOME_MOVIMENTACAO[m.tipo]}</strong>
                {m.lote !== 'SEM-LOTE' && <> · lote {m.lote}</>}
                {m.custoUnitario !== null && <> · custo {formatarMoeda(m.custoUnitario)}</>}
                <br />
                <small>
                  {new Date(m.criadoEm).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })} · {m.usuario}
                  {m.motivo ? ` · ${m.motivo}` : ''}
                </small>
              </li>
            ))}
          </ul>
        )}
      </section>

      <Modal titulo="Entrada no estoque" aberto={modal === 'entrada'} onFechar={() => setModal(null)}>
        <FormEntrada produto={produto} onFeito={(e) => concluir(e, 'Entrada registrada.')} />
      </Modal>
      <Modal titulo="Baixa no estoque" aberto={modal === 'baixa'} onFechar={() => setModal(null)}>
        <FormBaixa estoque={estoque} onFeito={(e) => concluir(e, 'Baixa registrada.')} />
      </Modal>
      <Modal titulo="Editar produto" aberto={modal === 'editar'} onFechar={() => setModal(null)}>
        <FormProduto inicial={produto} onSalvar={salvarEdicao} />
      </Modal>
    </section>
  );
}
