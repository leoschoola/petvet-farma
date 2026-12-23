import { useEffect, useState } from 'react';
import { buscarProdutos } from '../../api/catalogo';
import { assinarAtendimento, listarParceiros, salvarAtendimento, tiposDeExame } from '../../api/clinica';
import { ErroApi, mensagemDeErro } from '../../api/config';
import type { Atendimento, ExameTipo, Parceiro, Produto, Termo, TipoVenda } from '../../api/tipos';
import { formatarMoeda, lerDecimal, paraUnidadeBase } from '../../utils/formatacao';
import { useAvisoAoSair } from '../../utils/useAvisoAoSair';
import Modal from '../Modal';
import FormTermo from './FormTermo';

interface LinhaReceita {
  produtoId: number;
  produto: string;
  tipoVenda: TipoVenda;
  controlado: boolean;
  /** Como a pessoa digitou: unidades, ou kg no granel. */
  quantidade: string;
  posologia: string;
  numeroNotificacao: string;
}
interface LinhaExame { exameTipoId: number; parceiroId: number }

interface Props {
  atendimento: Atendimento;
  termos: Termo[];
  /** Termos que já autorizaram outro procedimento: não servem de novo. */
  termosUsados: (number | null)[];
  onMudou: (a: Atendimento) => void;
  /** 409: outra tela salvou antes; busca a versão atual. */
  onRecarregar: () => void;
}

const numeroTexto = (n: number | null) => (n === null ? '' : String(n).replace('.', ','));
const TEXTOS = ['queixa', 'subjetivo', 'objetivo', 'avaliacao', 'plano', 'proximosPassos'] as const;
type CampoTexto = (typeof TEXTOS)[number];

export default function EditorAtendimento({ atendimento, termos, termosUsados, onMudou, onRecarregar }: Props) {
  const [versao, setVersao] = useState(atendimento.versao);
  const [textos, setTextos] = useState(
    () => Object.fromEntries(TEXTOS.map((c) => [c, atendimento[c] ?? ''])) as Record<CampoTexto, string>);
  const [peso, setPeso] = useState(numeroTexto(atendimento.pesoKg));
  const [temperatura, setTemperatura] = useState(numeroTexto(atendimento.temperatura));
  const [termoId, setTermoId] = useState<number | null>(atendimento.termo?.id ?? null);
  const [receita, setReceita] = useState<LinhaReceita[]>(() => atendimento.prescricoes.map((p) => ({
    produtoId: p.produtoId, produto: p.produto, tipoVenda: p.tipoVenda, controlado: p.controlado,
    quantidade: numeroTexto(p.tipoVenda === 'GRANEL' ? p.quantidade / 1000 : p.quantidade), posologia: p.posologia,
    numeroNotificacao: p.numeroNotificacao ?? '',
  })));
  const [exames, setExames] = useState<LinhaExame[]>(
    () => atendimento.exames.map((e) => ({ exameTipoId: e.exameTipoId, parceiroId: e.parceiroIndicadoId })));
  const [tipos, setTipos] = useState<ExameTipo[]>([]);
  const [parceiros, setParceiros] = useState<Parceiro[]>([]);
  const [busca, setBusca] = useState('');
  const [achados, setAchados] = useState<Produto[]>([]);
  const [erro, setErro] = useState('');
  const [conflito, setConflito] = useState(false);
  const [aviso, setAviso] = useState('');
  const [enviando, setEnviando] = useState(false);
  const [confirmando, setConfirmando] = useState(false);

  const exigeTermo = atendimento.tipo === 'CIRURGIA' || atendimento.tipo === 'EUTANASIA';
  const [termosNovos, setTermosNovos] = useState<Termo[]>([]);
  const [registrandoTermo, setRegistrandoTermo] = useState(false);
  const termosDoTipo = [...termosNovos, ...termos]
    .filter((t) => t.tipo === atendimento.tipo && t.status === 'ASSINADO' && !termosUsados.includes(t.id));
  // Tudo o que vai para a API, em texto: diferente do último salvo = há alteração pendente.
  const conteudo = JSON.stringify([textos, peso, temperatura, termoId, receita, exames]);
  const [salvoCom, setSalvoCom] = useState(conteudo);
  const pendente = conteudo !== salvoCom;
  useAvisoAoSair(pendente);
  const buscando = busca.trim().length >= 2;

  useEffect(() => {
    Promise.all([tiposDeExame(), listarParceiros()]).then(([t, p]) => {
      setTipos(t);
      setParceiros(p);
    }).catch((e) => setErro(mensagemDeErro(e)));
  }, []);

  useEffect(() => {
    if (!buscando) return;
    let ativo = true;
    const timer = setTimeout(() => {
      buscarProdutos(busca.trim()).then((l) => ativo && setAchados(l.slice(0, 6))).catch(() => ativo && setAchados([]));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [busca, buscando]);

  const mudarTexto = (campo: CampoTexto, valor: string) => {
    setTextos((t) => ({ ...t, [campo]: valor }));
  };
  const mudarItem = (i: number, parte: Partial<LinhaReceita>) => {
    setReceita((r) => r.map((x, j) => (j === i ? { ...x, ...parte } : x)));
  };

  function receitar(p: Produto) {
    setBusca('');
    setAchados([]);
    setReceita((r) => (r.some((x) => x.produtoId === p.id) ? r : [...r, {
      produtoId: p.id, produto: p.nome, tipoVenda: p.tipoVenda, controlado: p.controlado, quantidade: p.tipoVenda === 'GRANEL' ? '' : '1',
      posologia: '', numeroNotificacao: '',
    }]));
  }

  /** Grava o rascunho e devolve a versão nova, ou null se falhou (o erro já está na tela). */
  async function gravar(): Promise<Atendimento | null> {
    const pesoKg = peso.trim() ? lerDecimal(peso) : null;
    const graus = temperatura.trim() ? lerDecimal(temperatura) : null;
    if (Number.isNaN(pesoKg)) return falhar('Peso inválido. Use, por exemplo, 12,5.');
    if (Number.isNaN(graus)) return falhar('Temperatura inválida. Use, por exemplo, 38,5.');
    const itens = receita.map((r) => ({ ...r, base: paraUnidadeBase(r.quantidade, r.tipoVenda) }));
    const semQuantidade = itens.find((r) => r.base === null);
    if (semQuantidade) return falhar(`Informe a quantidade de ${semQuantidade.produto}.`);
    const vazio = (t: string) => t.trim() || null;
    try {
      const salvo = await salvarAtendimento(atendimento.id, {
        versao, queixa: vazio(textos.queixa), subjetivo: vazio(textos.subjetivo), objetivo: vazio(textos.objetivo), pesoKg,
        temperatura: graus, avaliacao: vazio(textos.avaliacao), plano: vazio(textos.plano), proximosPassos: vazio(textos.proximosPassos),
        termoId, exames,
        prescricoes: itens.map((r) => ({ produtoId: r.produtoId, quantidade: r.base as number, posologia: r.posologia,
          numeroNotificacao: vazio(r.numeroNotificacao) })),
      });
      setVersao(salvo.versao);
      setSalvoCom(conteudo);
      return salvo;
    } catch (e) {
      setConflito(e instanceof ErroApi && e.status === 409);
      return falhar(mensagemDeErro(e));
    }
  }

  function falhar(mensagem: string): null {
    setErro(mensagem);
    return null;
  }

  async function executar(assinar: boolean) {
    if (enviando) return;
    setErro('');
    setAviso('');
    setConflito(false);
    setConfirmando(false);
    setEnviando(true);
    try {
      const salvo = await gravar();
      if (!salvo) return;
      if (assinar) onMudou(await assinarAtendimento(atendimento.id, salvo.versao));
      else setAviso('Rascunho salvo.');
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      setEnviando(false);
    }
  }

  const area = (campo: CampoTexto, rotulo: string, max: number, dica?: string) => (
    <div className="campo">
      <label htmlFor={`s-${campo}`}>{rotulo}</label>
      <textarea id={`s-${campo}`} value={textos[campo]} maxLength={max} onChange={(e) => mudarTexto(campo, e.target.value)}
        aria-describedby={dica ? `s-${campo}-dica` : undefined} />
      {dica && <p id={`s-${campo}-dica`} className="campo__dica">{dica}</p>}
    </div>
  );

  return (
    <>
      <form className="soap" onSubmit={(e) => { e.preventDefault(); void executar(false); }} aria-label="Prontuário">
        {exigeTermo && (
          <div className="campo">
            <label htmlFor="s-termo">Termo assinado pelo tutor</label>
            <select id="s-termo" value={termoId ?? ''} onChange={(e) => setTermoId(e.target.value ? Number(e.target.value) : null)}>
              <option value="">Escolha o termo</option>
              {termosDoTipo.map((t) => <option key={t.id} value={t.id}>{t.procedimento}, assinado por {t.responsavelNome}</option>)}
            </select>
            <p className="campo__dica">
              Sem termo não dá para assinar, e cada termo vale para um procedimento.
            </p>
            <button type="button" className="botao botao--contorno" style={{ justifySelf: 'start' }} onClick={() => setRegistrandoTermo(true)}>
              Registrar termo
            </button>
          </div>
        )}
        <div className="campo">
          <label htmlFor="s-queixa">Queixa principal</label>
          <input id="s-queixa" value={textos.queixa} maxLength={500} onChange={(e) => mudarTexto('queixa', e.target.value)} />
        </div>
        {area('subjetivo', 'S: o que o tutor conta', 5000)}
        <div className="linha-campos">
          <div className="campo">
            <label htmlFor="s-peso">Peso (kg)</label>
            <input id="s-peso" inputMode="decimal" value={peso} onChange={(e) => setPeso(e.target.value)} />
          </div>
          <div className="campo">
            <label htmlFor="s-temperatura">Temperatura (°C)</label>
            <input id="s-temperatura" inputMode="decimal" value={temperatura} onChange={(e) => setTemperatura(e.target.value)} />
          </div>
        </div>
        {area('objetivo', 'O: exame físico', 5000)}
        {area('avaliacao', 'A: avaliação', 5000)}
        {area('plano', 'P: plano', 5000)}
        {area('proximosPassos', 'Próximos passos', 1000, 'É o que a próxima veterinária vai ler primeiro.')}

        <fieldset className="soap__bloco">
          <legend>Receita</legend>
          <div className="campo">
            <label htmlFor="s-busca">Adicionar produto</label>
            <input id="s-busca" type="search" autoComplete="off" value={busca} onChange={(e) => setBusca(e.target.value)} placeholder="Nome do remédio" />
            {buscando && achados.length > 0 && (
              <ul className="resultados" aria-label="Produtos encontrados">
                {achados.map((p) => (
                  <li key={p.id}>
                    <button type="button" onClick={() => receitar(p)}>
                      <span><strong>{p.nome}</strong><small>{p.controlado ? 'Controlado' : p.categoria.nome}{p.disponivel ? '' : ' · sem estoque'}</small></span>
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
          {receita.map((r, i) => (
            <div key={r.produtoId} className="item-receita" role="group" aria-label={r.produto}>
              <div className="item-receita__topo">
                <strong>{r.produto}{r.controlado && <span className="selo selo--off" style={{ marginLeft: 8 }}>Controlado</span>}</strong>
                <button type="button" className="botao botao--texto" aria-label={`Tirar ${r.produto} da receita`}
                  onClick={() => setReceita((l) => l.filter((_, j) => j !== i))}>Tirar</button>
              </div>
              <div className="campo">
                <label htmlFor={`r-q-${r.produtoId}`}>{r.tipoVenda === 'GRANEL' ? 'Peso (kg)' : 'Quantidade'}</label>
                <input id={`r-q-${r.produtoId}`} inputMode="decimal" value={r.quantidade} onChange={(e) => mudarItem(i, { quantidade: e.target.value })} />
              </div>
              <div className="campo">
                <label htmlFor={`r-p-${r.produtoId}`}>Como usar</label>
                <input id={`r-p-${r.produtoId}`} value={r.posologia} maxLength={300} onChange={(e) => mudarItem(i, { posologia: e.target.value })} />
              </div>
              {r.controlado && (
                <div className="campo item-receita__larga">
                  <label htmlFor={`r-n-${r.produtoId}`}>Número da notificação (MAPA)</label>
                  <input id={`r-n-${r.produtoId}`} value={r.numeroNotificacao} maxLength={30} onChange={(e) => mudarItem(i, { numeroNotificacao: e.target.value })} />
                </div>
              )}
            </div>
          ))}
        </fieldset>

        <fieldset className="soap__bloco">
          <legend>Exames terceirizados</legend>
          {exames.map((e, i) => (
            <div key={i} className="linha-campos" role="group" aria-label={`Exame ${i + 1}`}>
              <div className="campo">
                <label htmlFor={`e-t-${i}`}>Exame</label>
                <select id={`e-t-${i}`} value={e.exameTipoId} onChange={(ev) => setExames((l) => l.map((x, j) => (j === i ? { ...x, exameTipoId: Number(ev.target.value) } : x)))}>
                  {tipos.map((t) => <option key={t.id} value={t.id}>{t.nome} ({formatarMoeda(t.preco)})</option>)}
                </select>
              </div>
              <div className="campo">
                <label htmlFor={`e-p-${i}`}>Parceiro</label>
                <select id={`e-p-${i}`} value={e.parceiroId} onChange={(ev) => setExames((l) => l.map((x, j) => (j === i ? { ...x, parceiroId: Number(ev.target.value) } : x)))}>
                  {parceiros.map((p) => <option key={p.id} value={p.id}>{p.nome}</option>)}
                </select>
              </div>
              <button type="button" className="botao botao--texto" style={{ justifySelf: 'start' }}
                onClick={() => setExames((l) => l.filter((_, j) => j !== i))}>Tirar exame</button>
            </div>
          ))}
          <button type="button" className="botao botao--contorno" style={{ justifySelf: 'start' }}
            disabled={tipos.length === 0 || parceiros.length === 0 || exames.length >= 10}
            onClick={() => setExames((l) => [...l, { exameTipoId: tipos[0].id, parceiroId: parceiros[0].id }])}>Pedir exame</button>
        </fieldset>

        {erro && <p role="alert" className="alerta">{erro}</p>}
        {conflito && <button type="button" className="botao botao--contorno" onClick={onRecarregar}>Recarregar o rascunho</button>}
        {aviso && !pendente && <p role="status" className="aviso-ok">{aviso}</p>}
        {confirmando ? (
          <div className="ficha-topo" role="group" aria-label="Confirmar assinatura">
            <p style={{ marginTop: 0 }}>Depois de assinado, o prontuário não muda mais: correções entram como adendo.</p>
            <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
              <button type="button" className="botao" onClick={() => executar(true)}>Assinar agora</button>
              <button type="button" className="botao botao--texto" onClick={() => setConfirmando(false)}>Voltar</button>
            </div>
          </div>
        ) : (
          <div style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
            <button type="submit" className="botao botao--contorno" disabled={enviando}>{enviando ? 'Salvando…' : 'Salvar rascunho'}</button>
            <button type="button" className="botao" disabled={enviando} onClick={() => setConfirmando(true)}>Assinar</button>
          </div>
        )}
      </form>
      {/* Fora do <form> do prontuário: formulário dentro de formulário não existe em HTML. */}
      <Modal titulo="Novo termo" aberto={registrandoTermo} onFechar={() => setRegistrandoTermo(false)}>
        <FormTermo petId={atendimento.pet.id} tutor={atendimento.pet.tutor}
          tipoInicial={atendimento.tipo === 'EUTANASIA' ? 'EUTANASIA' : 'CIRURGIA'}
          onSalvo={(t) => {
            setTermosNovos((l) => [t, ...l]);
            if (t.tipo === atendimento.tipo && t.status === 'ASSINADO') setTermoId(t.id);
            setRegistrandoTermo(false);
          }} />
      </Modal>
    </>
  );
}
