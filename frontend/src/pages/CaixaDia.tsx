import { useCallback, useEffect, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import {
  caixaAtual, fecharCaixa, historicoCaixas, lancarNoCaixa, listarTaxas, salvarTaxas, vendasDoCaixa,
} from '../api/balcao';
import { mensagemDeErro } from '../api/config';
import {
  NOME_FORMA, type Caixa, type CaixaResumo, type TaxaCartao, type TipoLancamentoCaixa, type VendaResumo,
} from '../api/tipos';
import AbrirCaixa from '../components/Balcao/AbrirCaixa';
import { useAuth } from '../context/AuthContext';
import { formatarMoeda, lerDecimal } from '../utils/formatacao';
import '../styles/estoque.css';
import '../styles/balcao.css';

const hora = (iso: string) => new Date(iso).toLocaleTimeString('pt-BR', { hour: '2-digit', minute: '2-digit' });
const dataHora = (iso: string) => new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' });

function Lancamento({ onFeito }: { onFeito: (c: Caixa) => void }) {
  const [tipo, setTipo] = useState<TipoLancamentoCaixa>('SANGRIA');
  const [valor, setValor] = useState('');
  const [motivo, setMotivo] = useState('');
  const [erro, setErro] = useState('');
  // Lançamento de caixa não se apaga (é imutável): o botão trava enquanto envia para um duplo clique não gravar dois.
  const [enviando, setEnviando] = useState(false);

  async function enviar(e: FormEvent) {
    e.preventDefault();
    if (enviando) return;
    setErro('');
    const numero = lerDecimal(valor);
    if (!Number.isFinite(numero) || numero <= 0) return setErro('Informe um valor maior que zero.');
    setEnviando(true);
    try {
      onFeito(await lancarNoCaixa(tipo, numero, motivo.trim()));
      setValor('');
      setMotivo('');
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label="Sangria ou suprimento">
      <fieldset className="escolha campo">
        <legend>Movimento de dinheiro</legend>
        <label><input type="radio" name="tipoLanc" checked={tipo === 'SANGRIA'} onChange={() => setTipo('SANGRIA')} /> Sangria (tirar)</label>
        <label><input type="radio" name="tipoLanc" checked={tipo === 'SUPRIMENTO'} onChange={() => setTipo('SUPRIMENTO')} /> Suprimento (pôr)</label>
      </fieldset>
      <div className="linha-campos">
        <div className="campo">
          <label htmlFor="lanc-valor">Valor (R$)</label>
          <input id="lanc-valor" inputMode="decimal" value={valor} onChange={(e) => setValor(e.target.value)} required />
        </div>
        <div className="campo">
          <label htmlFor="lanc-motivo">Motivo</label>
          <input id="lanc-motivo" value={motivo} onChange={(e) => setMotivo(e.target.value)} required maxLength={200} />
        </div>
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao botao--contorno" disabled={enviando}>{enviando ? 'Registrando…' : 'Registrar'}</button>
    </form>
  );
}

function Fechamento({ caixa, onFechado, onAtualizado }: {
  caixa: Caixa; onFechado: (c: Caixa) => void; onAtualizado: (c: Caixa) => void;
}) {
  const [contado, setContado] = useState('');
  const [justificativa, setJustificativa] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const numero = contado.trim() ? lerDecimal(contado) : NaN;
  const diferenca = Number.isFinite(numero) ? Math.round((numero - caixa.dinheiroEsperado) * 100) / 100 : null;

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    if (!Number.isFinite(numero) || numero < 0) return setErro('Informe quanto dinheiro você contou na gaveta.');
    if (enviando) return;
    setEnviando(true);
    try {
      // A tela pode estar aberta desde cedo: confere se entrou venda ou sangria desde então.
      const atual = await caixaAtual();
      if (atual && atual.dinheiroEsperado !== caixa.dinheiroEsperado) {
        onAtualizado(atual);
        return setErro('Entraram movimentos desde que a tela abriu. Confira o novo valor esperado.');
      }
      onFechado(await fecharCaixa(numero, justificativa.trim() || null));
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label="Fechar caixa">
      <div className="campo">
        <label htmlFor="contado">Dinheiro contado na gaveta (R$)</label>
        <input id="contado" inputMode="decimal" value={contado} onChange={(e) => setContado(e.target.value)} required />
        {diferenca !== null && (
          <p className={diferenca === 0 ? 'campo__dica' : 'campo__erro'} aria-live="polite">
            {diferenca === 0 ? 'Bate com o esperado.' : `Diferença de ${formatarMoeda(diferenca)}: explique abaixo.`}
          </p>
        )}
      </div>
      {diferenca !== null && diferenca !== 0 && (
        <div className="campo">
          <label htmlFor="justificativa">Justificativa</label>
          <input id="justificativa" value={justificativa} onChange={(e) => setJustificativa(e.target.value)} maxLength={200} />
        </div>
      )}
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={enviando}>Fechar caixa</button>
    </form>
  );
}

function Taxas() {
  const [taxas, setTaxas] = useState<TaxaCartao[]>([]);
  const [textos, setTextos] = useState<Record<string, string>>({});
  const [aviso, setAviso] = useState('');
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);
  const chave = (t: TaxaCartao) => `${t.forma}-${t.parcelas}`;

  useEffect(() => {
    listarTaxas().then((l) => {
      setTaxas(l);
      setTextos(Object.fromEntries(l.map((t) => [chave(t), String(t.percentual).replace('.', ',')])));
    }).catch((e) => setErro(mensagemDeErro(e)));
  }, []);

  async function salvar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    setAviso('');
    try {
      const novas = taxas.map((t) => ({ ...t, percentual: lerDecimal(textos[chave(t)] ?? '') }));
      if (novas.some((t) => !Number.isFinite(t.percentual))) return setErro('Preencha todas as taxas.');
      setEnviando(true);
      setTaxas(await salvarTaxas(novas));
      setAviso('Taxas salvas.');
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form onSubmit={salvar} aria-label="Taxas de cartão">
      <div className="taxas">
        {taxas.map((t) => (
          <div className="campo" key={chave(t)}>
            <label htmlFor={`taxa-${chave(t)}`}>{t.forma === 'DEBITO' ? 'Débito' : `Crédito ${t.parcelas}x`} (%)</label>
            <input id={`taxa-${chave(t)}`} inputMode="decimal" value={textos[chave(t)] ?? ''}
              onChange={(e) => setTextos((x) => ({ ...x, [chave(t)]: e.target.value }))} />
          </div>
        ))}
      </div>
      {aviso && <p role="status" className="sucesso">{aviso}</p>}
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao botao--contorno" style={{ marginTop: 12 }} disabled={enviando}>Salvar taxas</button>
    </form>
  );
}

/** Caixa do dia: resumo, sangria/suprimento, vendas e fechamento. O dono vê taxas e histórico. */
export default function CaixaDia() {
  const { usuario } = useAuth();
  const dono = usuario?.perfil === 'DONO';
  const [caixa, setCaixa] = useState<Caixa | null | undefined>(undefined);
  const [fechado, setFechado] = useState<Caixa | null>(null);
  const [vendas, setVendas] = useState<VendaResumo[]>([]);
  const [historico, setHistorico] = useState<CaixaResumo[]>([]);
  const [erro, setErro] = useState('');

  const carregarVendas = useCallback((c: Caixa | null) => {
    if (c) vendasDoCaixa(c.id).then(setVendas).catch(() => setVendas([]));
  }, []);

  useEffect(() => {
    caixaAtual().then((c) => {
      setCaixa(c);
      carregarVendas(c);
    }).catch((e) => setErro(mensagemDeErro(e)));
    if (dono) historicoCaixas().then(setHistorico).catch(() => setHistorico([]));
  }, [dono, carregarVendas]);

  const extras = dono && (
    <>
      <section aria-labelledby="t-taxas" className="bloco">
        <h2 id="t-taxas">Taxas de cartão</h2>
        <p className="pagina__sub">Só você vê. Valem para as próximas vendas.</p>
        <Taxas />
      </section>
      {historico.length > 0 && (
        <section aria-labelledby="t-historico" className="bloco">
          <h2 id="t-historico">Caixas anteriores</h2>
          <ul className="historico" aria-label="Caixas anteriores">
            {historico.map((h) => (
              <li key={h.id}>
                <strong>{dataHora(h.abertoEm)}</strong> · {h.abertoPor} · {h.status === 'ABERTO' ? 'aberto' : 'fechado'}
                {h.diferenca !== null && h.diferenca !== 0 && <> · <span className="negativo">diferença {formatarMoeda(h.diferenca)}</span></>}
              </li>
            ))}
          </ul>
        </section>
      )}
    </>
  );

  if (caixa === undefined) {
    return (
      <section className="container pagina">
        <h1>Caixa</h1>
        {erro ? <p role="alert" className="alerta">{erro}</p> : <p aria-live="polite">Carregando…</p>}
      </section>
    );
  }

  if (caixa === null) {
    return (
      <section className="container pagina">
        <h1>Caixa</h1>
        {fechado && (
          <div role="status" className={fechado.diferenca === 0 ? 'sucesso' : 'alerta'}>
            Caixa fechado. {fechado.diferenca === 0 ? 'O dinheiro bateu com o esperado.'
              : `Diferença de ${formatarMoeda(fechado.diferenca ?? 0)}.`}
          </div>
        )}
        <AbrirCaixa onAberto={(c) => { setFechado(null); setCaixa(c); setVendas([]); }} />
        {extras}
      </section>
    );
  }

  return (
    <section className="container pagina">
      <div className="cabecalho-secao">
        <h1>Caixa</h1>
        <Link to="/balcao" className="botao">Balcão</Link>
      </div>
      <p className="pagina__sub">Aberto por {caixa.abertoPor} em {dataHora(caixa.abertoEm)}</p>

      <dl className="resumo-caixa" aria-label="Resumo do caixa">
        <div><dt>Fundo de troco</dt><dd>{formatarMoeda(caixa.valorAbertura)}</dd></div>
        <div><dt>Vendas</dt><dd>{caixa.quantidadeVendas} · {formatarMoeda(caixa.totalVendas)}</dd></div>
        {caixa.porForma.map((f) => (
          <div key={f.forma}><dt>{NOME_FORMA[f.forma]}</dt><dd>{formatarMoeda(f.total)}{f.taxas !== null && f.taxas > 0 ? ` (taxa ${formatarMoeda(f.taxas)})` : ''}</dd></div>
        ))}
        <div><dt>Suprimentos</dt><dd>{formatarMoeda(caixa.suprimentos)}</dd></div>
        <div><dt>Sangrias</dt><dd>− {formatarMoeda(caixa.sangrias)}</dd></div>
        <div className="resumo-caixa__destaque"><dt>Dinheiro esperado na gaveta</dt><dd>{formatarMoeda(caixa.dinheiroEsperado)}</dd></div>
        {caixa.taxas !== null && <div><dt>Taxas das maquininhas</dt><dd>− {formatarMoeda(caixa.taxas)}</dd></div>}
        {caixa.liquido !== null && <div className="resumo-caixa__destaque"><dt>Líquido do dia</dt><dd>{formatarMoeda(caixa.liquido)}</dd></div>}
      </dl>

      <div className="balcao__colunas">
        <section aria-labelledby="t-lanc" className="bloco">
          <h2 id="t-lanc">Sangria e suprimento</h2>
          <Lancamento onFeito={setCaixa} />
          {caixa.lancamentos.length > 0 && (
            <ul className="historico" aria-label="Movimentos de dinheiro">
              {caixa.lancamentos.map((l) => (
                <li key={l.id}>
                  <span className={l.tipo === 'SANGRIA' ? 'negativo' : 'positivo'}>
                    {l.tipo === 'SANGRIA' ? '−' : '+'} {formatarMoeda(l.valor)}
                  </span>{' '}
                  <small>{hora(l.criadoEm)} · {l.usuario} · {l.motivo}</small>
                </li>
              ))}
            </ul>
          )}
        </section>
        <section aria-labelledby="t-fechar" className="bloco">
          <h2 id="t-fechar">Fechar o caixa</h2>
          <Fechamento caixa={caixa} onAtualizado={(c) => { setCaixa(c); carregarVendas(c); }} onFechado={(c) => { setFechado(c); setCaixa(null); if (dono) historicoCaixas().then(setHistorico).catch(() => undefined); }} />
        </section>
      </div>

      <section aria-labelledby="t-vendas" className="bloco">
        <h2 id="t-vendas">Vendas de hoje</h2>
        {vendas.length === 0 ? <p className="pagina__sub">Nenhuma venda ainda.</p> : (
          <ul className="historico" aria-label="Vendas do caixa">
            {vendas.map((v) => (
              <li key={v.id}>
                <strong>{formatarMoeda(v.total)}</strong> · {NOME_FORMA[v.formaPagamento]}{v.parcelas > 1 ? ` ${v.parcelas}x` : ''}
                <br />
                <small>nº {v.id} · {hora(v.criadoEm)} · {v.vendedor}{v.cliente ? ` · ${v.cliente}` : ''}</small>
              </li>
            ))}
          </ul>
        )}
      </section>
      {extras}
    </section>
  );
}
