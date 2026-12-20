import { useEffect, useState } from 'react';
import { buscarLoja, type Loja } from '../api/loja';
import { Link } from 'react-router-dom';
import { mensagemDeErro } from '../api/config';
import InfoLoja from '../components/InfoLoja';
import './Home.css';

const SERVICOS = [
  { titulo: 'Consulta veterinária', texto: 'Atendimento clínico, cirurgias leves e prontuário digital.' },
  { titulo: 'Vacinação', texto: 'Carteira de vacinas do seu pet e lembrete da próxima dose.' },
  { titulo: 'Farmácia', texto: 'Medicamentos para cães e gatos, com receita quando exigida.' },
  { titulo: 'Ração a granel', texto: 'Leve só o quanto precisa, com preço por quilo.' },
  { titulo: 'Entrega', texto: 'Até 3 km da loja, frete fixo de R$ 5,00.' },
];

type Estado =
  | { tipo: 'carregando' }
  | { tipo: 'erro'; mensagem: string }
  | { tipo: 'pronto'; loja: Loja };

export default function Home() {
  const [estado, setEstado] = useState<Estado>({ tipo: 'carregando' });

  useEffect(() => {
    let ativo = true;
    buscarLoja()
      .then((loja) => ativo && setEstado({ tipo: 'pronto', loja }))
      .catch((erro) => ativo && setEstado({ tipo: 'erro', mensagem: mensagemDeErro(erro) }));
    // Evita atualizar o estado se a página for desmontada antes da resposta chegar.
    return () => {
      ativo = false;
    };
  }, []);

  return (
    <>
      <section className="capa">
        <div className="container capa__conteudo">
          <img src="/logo.png" alt="Logo PetVet Farma" className="capa__logo" width={96} height={96} />
          <h1>PetVet Farma</h1>
          <p>Ração, medicamentos e clínica para cães e gatos. Jardim São João, São Paulo.</p>
        </div>
      </section>

      <div className="container home__corpo">
        <section aria-labelledby="titulo-servicos">
          <h2 id="titulo-servicos" className="home__titulo">
            O que fazemos
          </h2>
          <ul className="servicos">
            {SERVICOS.map((servico) => (
              <li key={servico.titulo} className="servicos__item">
                <strong>{servico.titulo}</strong>
                <span>{servico.texto}</span>
              </li>
            ))}
          </ul>
          <p className="home__nota">Atendemos somente cães e gatos.</p>
          <p>
            <Link to="/produtos" className="botao">Ver produtos</Link>
          </p>
        </section>

        {estado.tipo === 'carregando' && <p aria-live="polite">Carregando dados da loja…</p>}
        {estado.tipo === 'erro' && (
          <p role="alert" className="home__erro">
            {estado.mensagem}
          </p>
        )}
        {estado.tipo === 'pronto' && <InfoLoja loja={estado.loja} />}
      </div>
    </>
  );
}
