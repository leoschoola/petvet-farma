import { useCallback, useEffect, useState } from 'react';
import { mensagemDeErro } from '../api/config';
import { clientesSumidos, convidarCliente, listarMensagens, reenviarMensagem } from '../api/retencao';
import type { ClienteSumido, Mensagem, StatusMensagem, TipoMensagem } from '../api/tipos';
import { formatarData, formatarDia, formatarTelefone } from '../utils/formatacao';
import { linkWhatsapp } from '../utils/painel';

const CORTES = [30, 60, 90];
const NOME_TIPO: Record<TipoMensagem, string> = { PEDIDO: 'Pedido', VACINA: 'Vacina', SUMIDO: 'Convite para voltar' };
const NOME_STATUS: Record<StatusMensagem, string> = {
  PENDENTE: 'na fila', ENVIANDO: 'enviando', ENVIADA: 'enviada', FALHOU: 'não chegou', CANCELADA: 'cancelada',
};

function Sumido({ cliente: c, enviando, onEnviar }: { cliente: ClienteSumido; enviando: boolean; onEnviar: () => void }) {
  return (
    <li className="sumido">
      <div>
        <strong>{c.cliente}</strong>{' '}
        {c.avisado && <span className="selo">já avisado</span>}
        {!c.aceitaWhatsapp && <span className="selo selo--off">não aceita mensagens</span>}
        <small>{c.dias} dias sem aparecer · última visita {formatarData(c.ultimaVisita)} · {formatarTelefone(c.telefone)}</small>
      </div>
      {c.aceitaWhatsapp && !c.avisado && (
        <>
          <p className="sumido__texto">{c.mensagem}</p>
          <div className="acoes">
            <button type="button" className="botao" disabled={enviando} onClick={onEnviar} aria-label={`Enviar mensagem para ${c.cliente}`}>
              Enviar mensagem
            </button>
            <a className="botao botao--contorno" href={linkWhatsapp(c.telefone, c.mensagem)} target="_blank" rel="noreferrer"
              aria-label={`Abrir conversa com ${c.cliente} no WhatsApp`}>
              Escrever eu mesmo
            </a>
          </div>
        </>
      )}
    </li>
  );
}

/** Dono: quem parou de vir e o que aconteceu com cada mensagem. */
export default function Retencao() {
  const [dias, setDias] = useState(30);
  const [sumidos, setSumidos] = useState<ClienteSumido[] | null>(null);
  const [mensagens, setMensagens] = useState<Mensagem[]>([]);
  const [erro, setErro] = useState('');
  const [enviando, setEnviando] = useState(false);

  const carregarMensagens = useCallback(() => {
    listarMensagens().then(setMensagens).catch((e) => setErro(mensagemDeErro(e)));
  }, []);
  useEffect(carregarMensagens, [carregarMensagens]);
  useEffect(() => {
    let ativo = true;
    clientesSumidos(dias).then((s) => ativo && setSumidos(s)).catch((e) => ativo && setErro(mensagemDeErro(e)));
    return () => {
      ativo = false;
    };
  }, [dias]);

  async function agir(acao: () => Promise<unknown>) {
    setErro('');
    setEnviando(true);
    try {
      await acao();
    } catch (e) {
      setErro(mensagemDeErro(e));
    } finally {
      // Também no erro: se o robô avisou o cliente antes, a tela mostra "já avisado".
      clientesSumidos(dias).then(setSumidos).catch(() => undefined);
      carregarMensagens();
      setEnviando(false);
    }
  }

  return (
    <section className="container pagina">
      <h1>Retenção</h1>
      <p className="pagina__sub">De segunda a sábado, às 10h, o sistema avisa as vacinas que vencem em até 7 dias e escreve para quem acabou de completar
        30, 60 ou 90 dias sem aparecer. Aqui você vê a lista e pode chamar alguém antes.</p>
      {erro && <p role="alert" className="alerta">{erro}</p>}

      <h2>Clientes sumidos</h2>
      <div className="filtros" role="group" aria-label="Sem aparecer há">
        {CORTES.map((c) => <button key={c} type="button" aria-pressed={dias === c} onClick={() => setDias(c)}>{c} dias</button>)}
      </div>
      {sumidos?.length === 0 && <p className="pagina__sub">Ninguém está há {dias} dias sem aparecer.</p>}
      {sumidos && sumidos.length > 0 && (
        <ul className="lista" aria-label="Clientes sumidos">
          {sumidos.map((c) => (
            <Sumido key={c.clienteId} cliente={c} enviando={enviando} onEnviar={() => agir(() => convidarCliente(c.clienteId))} />
          ))}
        </ul>
      )}

      <div className="secao">
        <div className="cabecalho-secao">
          <h2>Mensagens</h2>
          <button type="button" className="botao botao--contorno" onClick={carregarMensagens}>Atualizar</button>
        </div>
        <p className="campo__dica">O WhatsApp ainda é simulado: a mensagem passa pela fila, mas não chega a ninguém.</p>
        {mensagens.length === 0 ? <p className="pagina__sub">Nenhuma mensagem ainda.</p> : (
          <ul className="lista" aria-label="Mensagens">
            {mensagens.map((m) => (
              <li key={m.id} className="lista__item">
                <div>
                  <strong>{m.cliente}</strong>{' '}
                  <span className={`selo${m.status === 'FALHOU' ? ' selo--off' : ''}`}>{NOME_STATUS[m.status]}</span>
                  <small>{NOME_TIPO[m.tipo]} · {formatarDia(m.criadoEm)}{m.motivo && ` · ${m.motivo}`}</small>
                  <small>{m.texto}</small>
                </div>
                {m.status === 'FALHOU' && (
                  <button type="button" className="botao botao--contorno" disabled={enviando} onClick={() => agir(() => reenviarMensagem(m.id))}>
                    Tentar de novo
                  </button>
                )}
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
