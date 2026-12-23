import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { buscarProdutos, listarCategorias } from '../api/catalogo';
import { mensagemDeErro } from '../api/config';
import type { Categoria, Produto } from '../api/tipos';
import FotoProduto from '../components/Produto/FotoProduto';
import { useAuth } from '../context/AuthContext';
import { useCarrinho } from '../context/CarrinhoContext';
import { formatarPreco } from '../utils/formatacao';
import '../styles/estoque.css';

/**
 * Vitrine pública e loja online. Quem não é da equipe põe no carrinho; produto com receita fica só
 * no balcão (a API recusa do mesmo jeito, a tela só evita a viagem).
 */
export default function Catalogo() {
  const [categorias, setCategorias] = useState<Categoria[]>([]);
  const [categoria, setCategoria] = useState<number | null>(null);
  const [busca, setBusca] = useState('');
  const [produtos, setProdutos] = useState<Produto[] | null>(null);
  const [erro, setErro] = useState('');
  const { usuario } = useAuth();
  const { itens, adicionar } = useCarrinho();
  const compra = !usuario || usuario.perfil === 'CLIENTE';

  useEffect(() => {
    listarCategorias().then(setCategorias).catch(() => setCategorias([]));
  }, []);

  useEffect(() => {
    let ativo = true;
    const timer = setTimeout(() => {
      buscarProdutos(busca.trim(), categoria)
        .then((lista) => ativo && (setProdutos(lista), setErro('')))
        .catch((e) => ativo && setErro(mensagemDeErro(e)));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [busca, categoria]);

  return (
    <section className="container pagina">
      <h1>Produtos</h1>
      <p className="pagina__sub">
        Preços da loja. Ração a granel é vendida por peso: o carrinho começa com 1 kg e você ajusta.
        {compra && itens.length > 0 && <> <Link to="/carrinho">Ver carrinho ({itens.length})</Link></>}
      </p>
      <div className="campo" style={{ maxWidth: 560 }}>
        <label htmlFor="busca-produto">Buscar produto</label>
        <input id="busca-produto" type="search" value={busca} onChange={(e) => setBusca(e.target.value)}
          placeholder="Nome ou código de barras" autoComplete="off" />
      </div>
      <div className="filtros" role="group" aria-label="Categorias">
        <button type="button" aria-pressed={categoria === null} onClick={() => setCategoria(null)}>Todas</button>
        {categorias.map((c) => (
          <button key={c.id} type="button" aria-pressed={categoria === c.id} onClick={() => setCategoria(c.id)}>{c.nome}</button>
        ))}
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}
      {produtos?.length === 0 && <p className="pagina__sub">Nenhum produto encontrado.</p>}
      <ul className="vitrine" aria-label="Produtos">
        {produtos?.map((p) => (
          <li key={p.id} className="vitrine__item">
            <FotoProduto produto={p} />
            <span className="vitrine__nome">{p.nome}</span>
            <span className="vitrine__preco">{formatarPreco(p.preco, p.tipoVenda)}</span>
            <span style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
              {p.exigeReceita && <span className="selo selo--receita">Exige receita</span>}
              {!p.disponivel && <span className="selo selo--off">Esgotado</span>}
            </span>
            {compra && p.disponivel && !p.exigeReceita && (
              <button type="button" className="botao botao--contorno vitrine__comprar" onClick={() => adicionar(p)}
                aria-label={`Adicionar ${p.nome} ao carrinho`}>
                {itens.some((i) => i.produtoId === p.id) ? 'Adicionar mais' : 'Adicionar'}
              </button>
            )}
            {compra && p.exigeReceita && <small className="pagina__sub" style={{ margin: 0 }}>Só no balcão, com a receita</small>}
          </li>
        ))}
      </ul>
    </section>
  );
}
