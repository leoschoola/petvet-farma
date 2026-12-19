import type { Loja } from '../../api/loja';
import { formatarCep, formatarTelefone } from '../../utils/formatacao';
import './InfoLoja.css';

interface Props {
  loja: Loja;
}

/** Localização, horário, contato e redes sociais da loja. */
export default function InfoLoja({ loja }: Props) {
  const { endereco } = loja;
  return (
    <section className="info-loja" aria-labelledby="titulo-onde-estamos">
      <h2 id="titulo-onde-estamos">Onde estamos</h2>
      <dl className="info-loja__lista">
        <div className="info-loja__linha">
          <dt className="rotulo">Endereço</dt>
          <dd>
            {endereco.logradouro}, {endereco.numero} · {endereco.bairro}
            <br />
            {endereco.cidade} - {endereco.uf}, {formatarCep(endereco.cep)}
          </dd>
        </div>
        <div className="info-loja__linha">
          <dt className="rotulo">Horário</dt>
          <dd>{loja.horarioFuncionamento}</dd>
        </div>
        <div className="info-loja__linha">
          <dt className="rotulo">Telefone e WhatsApp</dt>
          <dd>
            <a href={`tel:+55${loja.telefone}`}>{formatarTelefone(loja.telefone)}</a>
          </dd>
        </div>
      </dl>
      <div className="info-loja__acoes">
        <a className="botao" href={loja.links.mapa} target="_blank" rel="noopener noreferrer">
          Como chegar
        </a>
        <a className="botao botao--contorno" href={loja.links.whatsapp} target="_blank" rel="noopener noreferrer">
          WhatsApp
        </a>
        <a className="botao botao--contorno" href={loja.links.instagram} target="_blank" rel="noopener noreferrer">
          Instagram
        </a>
      </div>
    </section>
  );
}
