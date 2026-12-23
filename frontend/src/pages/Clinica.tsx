import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { buscarPacientes, meusRascunhos, vacinasProximas } from '../api/clinica';
import { mensagemDeErro } from '../api/config';
import { NOME_ATENDIMENTO, type AtendimentoResumo, type PetClinica, type VacinaProxima } from '../api/tipos';
import { formatarData, formatarDia, formatarTelefone, idade } from '../utils/formatacao';

/** Início da veterinária: achar o paciente, terminar o que ficou em rascunho e ver as vacinas vencendo. */
export default function Clinica() {
  const [busca, setBusca] = useState('');
  const [pets, setPets] = useState<PetClinica[]>([]);
  const [rascunhos, setRascunhos] = useState<AtendimentoResumo[]>([]);
  const [vacinas, setVacinas] = useState<VacinaProxima[]>([]);
  const [erro, setErro] = useState('');
  const termo = busca.trim();
  const buscando = termo.length >= 2;

  useEffect(() => {
    Promise.all([meusRascunhos(), vacinasProximas(30)])
      .then(([r, v]) => {
        setRascunhos(r);
        setVacinas(v);
      })
      .catch((e) => setErro(mensagemDeErro(e)));
  }, []);

  useEffect(() => {
    if (!buscando) return;
    let ativo = true;
    const timer = setTimeout(() => {
      buscarPacientes(termo).then((l) => ativo && setPets(l)).catch((e) => ativo && setErro(mensagemDeErro(e)));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [termo, buscando]);

  return (
    <section className="container pagina">
      <h1>Clínica</h1>
      <div className="campo" role="search">
        <label htmlFor="busca-paciente">Buscar paciente</label>
        <input id="busca-paciente" type="search" value={busca} onChange={(e) => setBusca(e.target.value)} autoComplete="off"
          placeholder="Nome do pet, do tutor ou CPF" />
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {buscando && (
        pets.length === 0 ? <p className="pagina__sub">Nenhum paciente encontrado.</p> : (
          <ul className="lista lista--links" aria-label="Pacientes">
            {pets.map((p) => (
              <li key={p.id} className="lista__item">
                <Link to={`/clinica/pets/${p.id}`}>
                  <strong>{p.nome}</strong>
                  <small>{p.especie === 'CAO' ? 'Cão' : 'Gato'} · {p.raca} · {idade(p.dataNascimento)}</small>
                  <small>Tutor: {p.tutor}</small>
                </Link>
                {!p.ativo && <span className="selo selo--off">Arquivado</span>}
              </li>
            ))}
          </ul>
        )
      )}

      <div className="secao">
        <h2>Para assinar</h2>
        {rascunhos.length === 0 ? <p className="pagina__sub">Nenhum atendimento em aberto.</p> : (
          <ul className="lista lista--links" aria-label="Atendimentos para assinar">
            {rascunhos.map((a) => (
              <li key={a.id} className="lista__item">
                <Link to={`/clinica/atendimentos/${a.id}`}>
                  <strong>{a.pet}: {NOME_ATENDIMENTO[a.tipo].toLowerCase()}</strong>
                  <small>Aberto em {formatarDia(a.iniciadoEm)}{a.queixa ? ` · ${a.queixa}` : ''}</small>
                </Link>
                <span className="selo selo--off">Rascunho</span>
              </li>
            ))}
          </ul>
        )}
      </div>

      <div className="secao">
        <h2>Vacinas dos próximos 30 dias</h2>
        {vacinas.length === 0 ? <p className="pagina__sub">Nenhuma dose vencendo.</p> : (
          <ul className="lista lista--links" aria-label="Vacinas vencendo">
            {vacinas.map((v) => (
              <li key={v.vacinaId} className="lista__item">
                <Link to={`/clinica/pets/${v.petId}`}>
                  <strong>{v.pet}: {v.nome}</strong>
                  <small>{v.tutor} · {formatarTelefone(v.tutorTelefone)}</small>
                </Link>
                <span className={v.atrasada ? 'selo selo--off' : 'selo'}>
                  {v.atrasada ? 'Atrasada desde' : 'Até'} {formatarData(v.proximaDose)}
                </span>
              </li>
            ))}
          </ul>
        )}
      </div>
    </section>
  );
}
