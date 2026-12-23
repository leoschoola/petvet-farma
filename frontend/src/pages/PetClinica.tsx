import { useCallback, useEffect, useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { abrirAtendimento, baixarTermo, buscarFicha } from '../api/clinica';
import { mensagemDeErro } from '../api/config';
import { NOME_ATENDIMENTO, NOME_TERMO, type FichaPet, type TipoAtendimento, type Vacina } from '../api/tipos';
import AlertasPet from '../components/Clinica/AlertasPet';
import FormAnularVacina from '../components/Clinica/FormAnularVacina';
import FormTermo from '../components/Clinica/FormTermo';
import FormVacina from '../components/Clinica/FormVacina';
import ListaVacinas from '../components/Clinica/ListaVacinas';
import Modal from '../components/Modal';
import { formatarDia, formatarTelefone, idade } from '../utils/formatacao';

export default function PetClinica() {
  const id = Number(useParams().id);
  const navegar = useNavigate();
  const [ficha, setFicha] = useState<FichaPet | null>(null);
  const [erro, setErro] = useState('');
  const [tipo, setTipo] = useState<TipoAtendimento>('CONSULTA');
  const [abrindo, setAbrindo] = useState(false);
  const [modal, setModal] = useState<'vacina' | 'termo' | null>(null);
  const [anulando, setAnulando] = useState<Vacina | null>(null);

  const carregar = useCallback(() => {
    buscarFicha(id).then(setFicha).catch((e) => setErro(mensagemDeErro(e)));
  }, [id]);
  useEffect(carregar, [carregar]);

  async function abrir() {
    setAbrindo(true);
    try {
      const a = await abrirAtendimento(id, tipo);
      navegar(`/clinica/atendimentos/${a.id}`);
    } catch (e) {
      setErro(mensagemDeErro(e));
      setAbrindo(false);
    }
  }

  const salvo = () => {
    setModal(null);
    setAnulando(null);
    carregar();
  };

  const arquivado = ficha?.pet.ativo === false;

  return (
    <section className="container pagina">
      <Link to="/clinica">← Clínica</Link>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {ficha && (
        <>
          <h1 style={{ marginTop: 12 }}>{ficha.pet.nome}</h1>
          <p className="pagina__sub" style={{ marginBottom: 0 }}>
            {ficha.pet.especie === 'CAO' ? 'Cão' : 'Gato'} · {ficha.pet.raca} · {ficha.pet.sexo === 'MACHO' ? 'macho' : 'fêmea'}
            {ficha.pet.castrado ? ' castrado' : ''} · {idade(ficha.pet.dataNascimento)}
            <br />Tutor: {ficha.pet.tutor}{ficha.pet.tutorTelefone && `, ${formatarTelefone(ficha.pet.tutorTelefone)}`}
          </p>
          {arquivado && <p role="note" className="alerta">Pet arquivado: o prontuário fica só para consulta, pelos 5 anos da norma do CFMV.</p>}
          <AlertasPet petId={id} alertas={ficha.alertas} onSalvo={arquivado ? undefined : (alertas) => setFicha({ ...ficha, alertas })} />

          {!arquivado && <div className="abrir-atendimento">
            <div className="campo">
              <label htmlFor="tipo-atendimento">Novo atendimento</label>
              <select id="tipo-atendimento" value={tipo} onChange={(e) => setTipo(e.target.value as TipoAtendimento)}>
                {(Object.keys(NOME_ATENDIMENTO) as TipoAtendimento[]).map((t) => <option key={t} value={t}>{NOME_ATENDIMENTO[t]}</option>)}
              </select>
            </div>
            <button type="button" className="botao" onClick={abrir} disabled={abrindo}>Abrir atendimento</button>
          </div>}

          <div className="secao">
            <h2>Histórico</h2>
            {ficha.atendimentos.length === 0 ? <p className="pagina__sub">Primeira vez na clínica.</p> : (
              <ul className="lista lista--links" aria-label="Histórico de atendimentos">
                {ficha.atendimentos.map((a) => (
                  <li key={a.id} className="lista__item">
                    <Link to={`/clinica/atendimentos/${a.id}`}>
                      <strong>{NOME_ATENDIMENTO[a.tipo]} de {formatarDia(a.iniciadoEm)}</strong>
                      <small>{a.queixa ?? 'Sem queixa registrada'} · {a.veterinaria}</small>
                    </Link>
                    {a.status === 'RASCUNHO' && <span className="selo selo--off">Rascunho</span>}
                  </li>
                ))}
              </ul>
            )}
          </div>

          <div className="secao">
            <div className="cabecalho-secao">
              <h2>Vacinas</h2>
              {!arquivado && <button type="button" className="botao botao--contorno" onClick={() => setModal('vacina')}>Registrar vacina</button>}
            </div>
            <ListaVacinas vacinas={ficha.vacinas} onAnular={setAnulando} />
          </div>

          <div className="secao">
            <div className="cabecalho-secao">
              <h2>Termos</h2>
              {!arquivado && <button type="button" className="botao botao--contorno" onClick={() => setModal('termo')}>Novo termo</button>}
            </div>
            {ficha.termos.length === 0 ? <p className="pagina__sub">Nenhum termo registrado.</p> : (
              <ul className="lista" aria-label="Termos">
                {ficha.termos.map((t) => (
                  <li key={t.id} className="lista__item">
                    <div>
                      <strong>{NOME_TERMO[t.tipo]}: {t.procedimento}</strong>
                      <small>{t.status === 'ASSINADO' ? 'Assinado' : 'Recusado'} por {t.responsavelNome} em {formatarDia(t.registradoEm)}</small>
                    </div>
                    <button type="button" className="botao botao--texto" aria-label={`PDF do termo ${t.procedimento}`}
                      onClick={() => baixarTermo(t.id).catch((e) => setErro(mensagemDeErro(e)))}>PDF</button>
                  </li>
                ))}
              </ul>
            )}
          </div>

          <Modal titulo="Registrar vacina" aberto={modal === 'vacina'} onFechar={() => setModal(null)}>
            <FormVacina petId={id} especie={ficha.pet.especie} onSalvo={salvo} />
          </Modal>
          <Modal titulo="Anular vacina" aberto={anulando !== null} onFechar={() => setAnulando(null)}>
            {anulando && <FormAnularVacina vacina={anulando} onSalvo={salvo} />}
          </Modal>
          <Modal titulo="Novo termo" aberto={modal === 'termo'} onFechar={() => setModal(null)}>
            <FormTermo petId={id} tutor={ficha.pet.tutor} onSalvo={salvo} />
          </Modal>
        </>
      )}
    </section>
  );
}
