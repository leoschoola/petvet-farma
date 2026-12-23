import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { buscarAtendimento, buscarFicha } from '../api/clinica';
import { mensagemDeErro } from '../api/config';
import { NOME_ATENDIMENTO, type Atendimento, type FichaPet } from '../api/tipos';
import AlertasPet from '../components/Clinica/AlertasPet';
import EditorAtendimento from '../components/Clinica/EditorAtendimento';
import LeituraAtendimento from '../components/Clinica/LeituraAtendimento';
import { formatarDia } from '../utils/formatacao';

export default function AtendimentoPagina() {
  const id = Number(useParams().id);
  const [atendimento, setAtendimento] = useState<Atendimento | null>(null);
  const [ficha, setFicha] = useState<FichaPet | null>(null);
  /** Muda ao pedir para recarregar: busca de novo e remonta o editor com o que está no servidor. */
  const [carga, setCarga] = useState(0);
  const [erro, setErro] = useState('');

  useEffect(() => {
    // Resposta atrasada (saiu da tela ou pediu outra carga) é ignorada: não pode apagar o que já foi digitado.
    let ativo = true;
    buscarAtendimento(id).then(async (a) => {
      const f = await buscarFicha(a.pet.id);
      if (!ativo) return;
      setFicha(f);
      setAtendimento(a);
    }).catch((e) => ativo && setErro(mensagemDeErro(e)));
    return () => {
      ativo = false;
    };
  }, [id, carga]);

  function recarregar() {
    setAtendimento(null);
    setCarga((c) => c + 1);
  }

  return (
    <section className="container pagina">
      {atendimento ? <Link to={`/clinica/pets/${atendimento.pet.id}`}>← Ficha de {atendimento.pet.nome}</Link> : <Link to="/clinica">← Clínica</Link>}
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {atendimento && ficha && (
        <>
          <h1 style={{ marginTop: 12 }}>{NOME_ATENDIMENTO[atendimento.tipo]}: {atendimento.pet.nome}</h1>
          <p className="pagina__sub" style={{ marginBottom: 0 }}>{formatarDia(atendimento.iniciadoEm)} · tutor {atendimento.pet.tutor}</p>
          <AlertasPet petId={atendimento.pet.id} alertas={ficha.alertas} />
          {atendimento.podeEditar
            ? <EditorAtendimento key={atendimento.id} atendimento={atendimento} termos={ficha.termos}
                termosUsados={ficha.atendimentos.filter((x) => x.id !== atendimento.id).map((x) => x.termoId)} onMudou={setAtendimento} onRecarregar={recarregar} />
            : <LeituraAtendimento atendimento={atendimento} onMudou={setAtendimento} />}
        </>
      )}
    </section>
  );
}
