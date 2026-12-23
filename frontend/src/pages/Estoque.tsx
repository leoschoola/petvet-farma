import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { alertasEstoque, listarEstoque } from '../api/catalogo';
import { mensagemDeErro } from '../api/config';
import type { AlertasEstoque, EstoqueItem } from '../api/tipos';
import { useAuth } from '../context/AuthContext';
import { formatarData, formatarQuantidade } from '../utils/formatacao';
import '../styles/estoque.css';

function textoValidade(dias: number): string {
  if (dias < 0) return `venceu há ${-dias} ${dias === -1 ? 'dia' : 'dias'}`;
  if (dias === 0) return 'vence hoje';
  return `vence em ${dias} ${dias === 1 ? 'dia' : 'dias'}`;
}

export default function Estoque() {
  const { usuario } = useAuth();
  const podeMovimentar = usuario?.perfil === 'DONO' || usuario?.perfil === 'FUNCIONARIO';
  const [busca, setBusca] = useState('');
  const [itens, setItens] = useState<EstoqueItem[] | null>(null);
  const [alertas, setAlertas] = useState<AlertasEstoque | null>(null);
  const [erro, setErro] = useState('');

  useEffect(() => {
    alertasEstoque(30).then(setAlertas).catch((e) => setErro(mensagemDeErro(e)));
  }, []);

  useEffect(() => {
    let ativo = true;
    const timer = setTimeout(() => {
      listarEstoque(busca.trim()).then((l) => ativo && setItens(l)).catch((e) => ativo && setErro(mensagemDeErro(e)));
    }, 250);
    return () => {
      ativo = false;
      clearTimeout(timer);
    };
  }, [busca]);

  return (
    <section className="container pagina">
      <div className="cabecalho-secao">
        <h1>Estoque</h1>
        {podeMovimentar && <Link to="/estoque/novo" className="botao">Novo produto</Link>}
      </div>
      {erro && <p role="alert" className="alerta">{erro}</p>}

      {alertas && (alertas.validade.length > 0 || alertas.reposicao.length > 0) && (
        <div className="alertas">
          {alertas.validade.length > 0 && (
            <section aria-labelledby="t-validade">
              <h2 id="t-validade">Validade nos próximos 30 dias</h2>
              <ul>
                {alertas.validade.map((a) => (
                  <li key={a.loteId}>
                    <Link to={`/estoque/${a.produtoId}`}>{a.produto}</Link>{' '}
                    <small>lote {a.lote} · {formatarQuantidade(a.quantidade, a.tipoVenda)} · </small>
                    <strong className={a.dias < 0 ? 'selo selo--alerta' : undefined}>{textoValidade(a.dias)}</strong>
                  </li>
                ))}
              </ul>
            </section>
          )}
          {alertas.reposicao.length > 0 && (
            <section aria-labelledby="t-reposicao">
              <h2 id="t-reposicao">Abaixo do estoque mínimo</h2>
              <ul>
                {alertas.reposicao.map((i) => (
                  <li key={i.produtoId}>
                    <Link to={`/estoque/${i.produtoId}`}>{i.nome}</Link>{' '}
                    <small>tem {formatarQuantidade(i.saldo, i.tipoVenda)}, mínimo {formatarQuantidade(i.estoqueMinimo, i.tipoVenda)}</small>
                  </li>
                ))}
              </ul>
            </section>
          )}
        </div>
      )}

      <div className="campo" style={{ maxWidth: 560, marginTop: 20 }}>
        <label htmlFor="busca-estoque">Buscar no estoque</label>
        <input id="busca-estoque" type="search" value={busca} onChange={(e) => setBusca(e.target.value)}
          placeholder="Nome ou código de barras" autoComplete="off" />
      </div>
      <ul className="tabela-estoque" aria-label="Produtos em estoque">
        {itens?.map((i) => (
          <li key={i.produtoId}>
            <Link to={`/estoque/${i.produtoId}`}>
              <span>
                <strong>{i.nome}</strong> {!i.ativo && <span className="selo selo--off">inativo</span>}
              </span>
              <span className="saldo">{formatarQuantidade(i.saldo, i.tipoVenda)}</span>
              <small>
                {i.categoria}
                {i.proximaValidade ? ` · próxima validade ${formatarData(i.proximaValidade)}` : ''}
              </small>
              <small style={{ textAlign: 'right' }}>{i.abaixoDoMinimo && i.ativo ? 'repor' : ''}</small>
            </Link>
          </li>
        ))}
      </ul>
      {itens?.length === 0 && <p className="pagina__sub">Nenhum produto encontrado.</p>}
    </section>
  );
}
