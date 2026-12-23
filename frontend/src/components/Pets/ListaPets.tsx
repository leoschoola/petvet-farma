import { useCallback, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { atualizarPet, cadastrarPet, desativarPet, listarPets } from '../../api/clientes';
import { mensagemDeErro } from '../../api/config';
import type { Pet } from '../../api/tipos';
import { formatarData, idade } from '../../utils/formatacao';
import FormPet from './FormPet';

interface Props {
  clienteId: number;
  /** Link "Vacinas e consultas" do pet (só para o tutor). */
  comSaude?: boolean;
}

type Modo = { tipo: 'lista' } | { tipo: 'novo' } | { tipo: 'editar'; pet: Pet };

/** Usada pelo cliente (Meus pets) e pela equipe (ficha do cliente): a API decide quem pode. */
export default function ListaPets({ clienteId, comSaude = false }: Props) {
  const [pets, setPets] = useState<Pet[] | null>(null);
  const [erro, setErro] = useState('');
  const [modo, setModo] = useState<Modo>({ tipo: 'lista' });

  const carregar = useCallback(() => {
    listarPets(clienteId).then(setPets).catch((e) => setErro(mensagemDeErro(e)));
  }, [clienteId]);

  useEffect(carregar, [carregar]);

  async function remover(pet: Pet) {
    setErro('');
    try {
      await desativarPet(pet.id);
      carregar();
    } catch (e) {
      setErro(mensagemDeErro(e));
    }
  }

  if (modo.tipo === 'novo') {
    return (
      <FormPet onCancelar={() => setModo({ tipo: 'lista' })}
        onSalvar={async (pedido) => {
          await cadastrarPet(clienteId, pedido);
          setModo({ tipo: 'lista' });
          carregar();
        }} />
    );
  }
  if (modo.tipo === 'editar') {
    return (
      <FormPet inicial={modo.pet} onCancelar={() => setModo({ tipo: 'lista' })}
        onSalvar={async (pedido) => {
          await atualizarPet(modo.pet.id, pedido);
          setModo({ tipo: 'lista' });
          carregar();
        }} />
    );
  }

  return (
    <>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {pets === null && !erro && <p>Carregando pets…</p>}
      {pets?.length === 0 && <p className="pagina__sub">Nenhum pet cadastrado ainda.</p>}
      <ul className="lista" aria-label="Pets">
        {pets?.map((pet) => (
          <li key={pet.id} className="lista__item">
            <div>
              <strong>{pet.nome}</strong>
              <small>
                {pet.especie === 'CAO' ? 'Cão' : 'Gato'} · {pet.raca.nome} · {pet.sexo === 'MACHO' ? 'macho' : 'fêmea'}
                {pet.castrado ? ', castrado' : ''}
              </small>
              <small>{idade(pet.dataNascimento)} · nasceu em {formatarData(pet.dataNascimento)}</small>
            </div>
            <div style={{ display: 'flex', flexWrap: 'wrap', justifyContent: 'flex-end' }}>
              {comSaude && (
                <Link to={`/meus-pets/${pet.id}`} className="botao botao--texto" aria-label={`Vacinas e consultas de ${pet.nome}`}>
                  Vacinas e consultas
                </Link>
              )}
              <button type="button" className="botao botao--texto" onClick={() => setModo({ tipo: 'editar', pet })}
                aria-label={`Editar ${pet.nome}`}>Editar</button>
              <button type="button" className="botao botao--texto" onClick={() => remover(pet)}
                aria-label={`Remover ${pet.nome}`}>Remover</button>
            </div>
          </li>
        ))}
      </ul>
      <button type="button" className="botao" style={{ marginTop: 16 }} onClick={() => setModo({ tipo: 'novo' })}>
        Cadastrar pet
      </button>
    </>
  );
}
