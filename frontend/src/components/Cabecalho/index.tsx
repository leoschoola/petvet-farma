import { useEffect, useState } from 'react';
import { Link, NavLink, useLocation, useNavigate } from 'react-router-dom';
import { meusAvisos } from '../../api/pedidos';
import { NOME_PERFIL, type Perfil } from '../../api/tipos';
import { useAuth } from '../../context/AuthContext';
import { useCarrinho } from '../../context/CarrinhoContext';
import './Cabecalho.css';

const MENU: Record<Perfil, { para: string; texto: string }[]> = {
  CLIENTE: [
    { para: '/produtos', texto: 'Produtos' },
    { para: '/carrinho', texto: 'Carrinho' },
    { para: '/meus-pedidos', texto: 'Meus pedidos' },
    { para: '/meus-pets', texto: 'Meus pets' },
    { para: '/minha-conta', texto: 'Minha conta' },
  ],
  FUNCIONARIO: [
    { para: '/balcao', texto: 'Balcão' },
    { para: '/pedidos', texto: 'Pedidos' },
    { para: '/caixa', texto: 'Caixa' },
    { para: '/clientes', texto: 'Clientes' },
    { para: '/estoque', texto: 'Estoque' },
    { para: '/minha-conta', texto: 'Minha conta' },
  ],
  VETERINARIO: [
    { para: '/clinica', texto: 'Clínica' },
    { para: '/clientes', texto: 'Clientes' },
    { para: '/estoque', texto: 'Estoque' },
    { para: '/minha-conta', texto: 'Minha conta' },
  ],
  DONO: [
    { para: '/painel', texto: 'Painel' },
    { para: '/balcao', texto: 'Balcão' },
    { para: '/pedidos', texto: 'Pedidos' },
    { para: '/caixa', texto: 'Caixa' },
    { para: '/clientes', texto: 'Clientes' },
    { para: '/estoque', texto: 'Estoque' },
    { para: '/retencao', texto: 'Retenção' },
    { para: '/exames', texto: 'Exames' },
    { para: '/equipe', texto: 'Equipe' },
    { para: '/minha-conta', texto: 'Minha conta' },
  ],
};

/** Logo sempre visível e clicável: volta ao início (pedido do Leo no feedback da v1). */
export default function Cabecalho() {
  const { usuario, sair } = useAuth();
  const navegar = useNavigate();
  const local = useLocation();
  const { quantidadeItens } = useCarrinho();
  const [naoLidas, setNaoLidas] = useState(0);
  const cliente = usuario?.perfil === 'CLIENTE';

  // Avisos novos do pedido (estilo app de entrega): confere ao trocar de tela.
  useEffect(() => {
    if (!cliente) return;
    let ativo = true;
    meusAvisos().then((a) => ativo && setNaoLidas(local.pathname === '/meus-pedidos' ? 0 : a.naoLidas)).catch(() => undefined);
    return () => {
      ativo = false;
    };
  }, [cliente, local.pathname]);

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
          <span style={{ display: 'flex', gap: 8 }}>
            {quantidadeItens > 0 && <Link to="/carrinho" className="botao botao--texto">Carrinho ({quantidadeItens})</Link>}
            <Link to="/entrar" className="botao botao--contorno">Entrar</Link>
          </span>
        )}
      </div>
      {usuario && (
        <nav className="cabecalho__menu" aria-label="Menu principal">
          <div className="container">
            {MENU[usuario.perfil].map((item) => (
              <NavLink key={item.para} to={item.para} end={item.para === '/pedidos'}>
                {item.texto}
                {item.para === '/carrinho' && quantidadeItens > 0 && (
                  <span className="contador" aria-label={`${quantidadeItens} no carrinho`}>{quantidadeItens}</span>
                )}
                {item.para === '/meus-pedidos' && naoLidas > 0 && (
                  <span className="contador" aria-label={`${naoLidas} avisos novos`}>{naoLidas}</span>
                )}
              </NavLink>
            ))}
          </div>
        </nav>
      )}
    </header>
  );
}
