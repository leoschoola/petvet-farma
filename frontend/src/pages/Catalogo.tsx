import { useEffect, useState } from 'react';
import { buscarProdutos, listarCategorias } from '../api/catalogo';
import { mensagemDeErro } from '../api/config';
import type { Categoria, Produto } from '../api/tipos';
import FotoProduto from '../components/Produto/FotoProduto';
import { formatarPreco } from '../utils/formatacao';
import '../styles/estoque.css';

/** Vitrine pública. A compra online entra na Fase 4; por enquanto, o cliente consulta preço e disponibilidade. */
export default function Catalogo() {
  const [categorias, setCategorias] = useState<Categoria[]>([]);
  const [categoria, setCategoria] = useState<number | null>(null);
  const [busca, setBusca] = useState('');
  const [produtos, setProdutos] = useState<Produto[] | null>(null);
  const [erro, setErro] = useState('');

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
      <p className="pagina__sub">Preços da loja. Ração a granel é vendida por peso.</p>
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
          </li>
        ))}
      </ul>
    </section>
  );
}
