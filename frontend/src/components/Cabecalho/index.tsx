import { Link, NavLink, useNavigate } from 'react-router-dom';
import { NOME_PERFIL, type Perfil } from '../../api/tipos';
import { useAuth } from '../../context/AuthContext';
import './Cabecalho.css';

const MENU: Record<Perfil, { para: string; texto: string }[]> = {
  CLIENTE: [
    { para: '/produtos', texto: 'Produtos' },
    { para: '/meus-pets', texto: 'Meus pets' },
    { para: '/minha-conta', texto: 'Minha conta' },
  ],
  FUNCIONARIO: [
    { para: '/balcao', texto: 'Balcão' },
    { para: '/caixa', texto: 'Caixa' },
    { para: '/clientes', texto: 'Clientes' },
    { para: '/estoque', texto: 'Estoque' },
  ],
  VETERINARIO: [
    { para: '/clientes', texto: 'Clientes' },
    { para: '/estoque', texto: 'Estoque' },
  ],
  DONO: [
    { para: '/balcao', texto: 'Balcão' },
    { para: '/caixa', texto: 'Caixa' },
    { para: '/clientes', texto: 'Clientes' },
    { para: '/estoque', texto: 'Estoque' },
    { para: '/equipe', texto: 'Equipe' },
  ],
};

/** Logo sempre visível e clicável: volta ao início (pedido do Leo no feedback da v1). */
export default function Cabecalho() {
  const { usuario, sair } = useAuth();
  const navegar = useNavigate();

  return (
    <header className="cabecalho">
      <div className="container cabecalho__conteudo">
        <Link to="/" className="cabecalho__marca" aria-label="PetVet Farma, voltar ao início">
          <img src="/logo.png" alt="" width={34} height={34} />
          <span className="cabecalho__nome">
            PetVet Farma
            {usuario && <small>{NOME_PERFIL[usuario.perfil]}</small>}
          </span>
        </Link>
        {usuario ? (
          <button type="button" className="botao botao--texto" onClick={() => {
            sair();
            navegar('/');
          }}>
            Sair
          </button>
        ) : (
          <Link to="/entrar" className="botao botao--contorno">Entrar</Link>
        )}
      </div>
      {usuario && (
        <nav className="cabecalho__menu" aria-label="Menu principal">
          <div className="container">
            {MENU[usuario.perfil].map((item) => (
              <NavLink key={item.para} to={item.para}>{item.texto}</NavLink>
            ))}
          </div>
        </nav>
      )}
    </header>
  );
}
