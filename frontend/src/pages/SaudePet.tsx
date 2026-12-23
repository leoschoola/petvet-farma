import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { baixarDeclaracao, baixarProntuario, carteiraDeVacinas, prontuarioDoPet } from '../api/clinica';
import { requisicao, mensagemDeErro } from '../api/config';
import { NOME_ATENDIMENTO, type AtendimentoResumo, type Pet, type Vacina } from '../api/tipos';
import ListaVacinas from '../components/Clinica/ListaVacinas';
import { formatarDia } from '../utils/formatacao';

/** Para o tutor: carteira de vacinas e cópia das consultas assinadas. */
export default function SaudePet() {
  const id = Number(useParams().id);
  const [dados, setDados] = useState<{ pet: Pet; vacinas: Vacina[]; consultas: AtendimentoResumo[] } | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    Promise.all([requisicao<Pet>(`/pets/${id}`), carteiraDeVacinas(id), prontuarioDoPet(id)])
      .then(([pet, vacinas, consultas]) => setDados({ pet, vacinas, consultas }))
      .catch((e) => setErro(mensagemDeErro(e)));
  }, [id]);

  const falhou = (e: unknown) => setErro(mensagemDeErro(e));

  return (
    <section className="container pagina">
      <Link to="/meus-pets">← Meus pets</Link>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {dados && (
        <>
          <h1 style={{ marginTop: 12 }}>{dados.pet.nome}</h1>
          <div className="secao">
            <h2>Carteira de vacinas</h2>
            <ListaVacinas vacinas={dados.vacinas} />
          </div>
          <div className="secao">
            <h2>Consultas</h2>
            {dados.consultas.length === 0 ? <p className="pagina__sub">Nenhuma consulta por aqui ainda.</p> : (
              <ul className="lista" aria-label="Consultas">
                {dados.consultas.map((a) => (
                  <li key={a.id} className="lista__item">
                    <div>
                      <strong>{NOME_ATENDIMENTO[a.tipo]} de {formatarDia(a.iniciadoEm)}</strong>
                      <small>{a.queixa ? `${a.queixa} · ` : ''}{a.veterinaria}</small>
                    </div>
                    <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'flex-end' }}>
                      <button type="button" className="botao botao--texto" onClick={() => baixarProntuario(a.id).catch(falhou)}>Prontuário (PDF)</button>
                      <button type="button" className="botao botao--texto" onClick={() => baixarDeclaracao(a.id).catch(falhou)}>Declaração (PDF)</button>
                    </div>
                  </li>
                ))}
              </ul>
            )}
          </div>
        </>
      )}
    </section>
  );
}
