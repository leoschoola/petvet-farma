import { useEffect, useState, type FormEvent } from 'react';
import { listarCategorias } from '../../api/catalogo';
import { mensagemDeErro } from '../../api/config';
import type { Categoria, Especie, Produto, ProdutoPedido, TipoVenda } from '../../api/tipos';
import { gtinValido } from '../../utils/gtin';
import { formatarQuantidade, lerDecimal, paraUnidadeBase } from '../../utils/formatacao';

interface Props {
  inicial?: Produto;
  onSalvar: (pedido: ProdutoPedido) => Promise<void>;
}

const precoTexto = (n: number) => n.toFixed(2).replace('.', ',');
const minimoTexto = (p: Produto) => {
  const minimo = p.estoqueMinimo ?? 0;
  return p.tipoVenda === 'GRANEL' ? String(minimo / 1000).replace('.', ',') : String(minimo);
};

export default function FormProduto({ inicial, onSalvar }: Props) {
  const [categorias, setCategorias] = useState<Categoria[]>([]);
  const [nome, setNome] = useState(inicial?.nome ?? '');
  const [descricao, setDescricao] = useState(inicial?.descricao ?? '');
  const [categoriaId, setCategoriaId] = useState<number | ''>(inicial?.categoria.id ?? '');
  const [codigo, setCodigo] = useState(inicial?.codigoBarras ?? '');
  const [especie, setEspecie] = useState<Especie | ''>(inicial?.especie ?? '');
  const [tipoVenda, setTipoVenda] = useState<TipoVenda>(inicial?.tipoVenda ?? 'UNIDADE');
  const [preco, setPreco] = useState(inicial ? precoTexto(inicial.preco) : '');
  const [minimo, setMinimo] = useState(inicial ? minimoTexto(inicial) : '0');
  const [exigeReceita, setExigeReceita] = useState(inicial?.exigeReceita ?? false);
  const [controlaValidade, setControlaValidade] = useState(inicial?.controlaValidade ?? false);
  const [controlado, setControlado] = useState(inicial?.controlado ?? false);
  const [ativo, setAtivo] = useState(inicial?.ativo ?? true);
  const [erro, setErro] = useState('');
  const [salvando, setSalvando] = useState(false);

  useEffect(() => {
    listarCategorias().then(setCategorias).catch((e) => setErro(mensagemDeErro(e)));
  }, []);

  const codigoComErro = codigo.trim() !== '' && !gtinValido(codigo.trim());
  const granel = tipoVenda === 'GRANEL';

  async function enviar(e: FormEvent) {
    e.preventDefault();
    setErro('');
    const precoNumero = lerDecimal(preco);
    const minimoBase = minimo.trim() === '' || minimo.trim() === '0' ? 0 : paraUnidadeBase(minimo, tipoVenda);
    if (codigoComErro) return setErro('Código de barras inválido: confira os números.');
    if (!Number.isFinite(precoNumero) || precoNumero <= 0) return setErro('Informe um preço maior que zero.');
    if (minimoBase === null) return setErro(granel ? 'Estoque mínimo em kg, por exemplo 5 ou 2,5.' : 'Estoque mínimo em unidades inteiras.');
    if (categoriaId === '') return setErro('Escolha a categoria.');
    setSalvando(true);
    try {
      await onSalvar({
        nome: nome.trim(), descricao: descricao.trim() || null, categoriaId, codigoBarras: codigo.trim() || null,
        especie: especie || null, tipoVenda, preco: precoNumero, exigeReceita, controlaValidade,
        controlado: exigeReceita && controlado, estoqueMinimo: minimoBase,
        ...(inicial ? { ativo } : {}),
      });
    } catch (falha) {
      setErro(mensagemDeErro(falha));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <form className="form" onSubmit={enviar} aria-label={inicial ? 'Editar produto' : 'Novo produto'}>
      <div className="campo">
        <label htmlFor="p-nome">Nome</label>
        <input id="p-nome" value={nome} onChange={(e) => setNome(e.target.value)} required maxLength={120} />
      </div>
      {!inicial && (
        <fieldset className="escolha campo">
          <legend>Como é vendido</legend>
          <label>
            <input type="radio" name="tipoVenda" checked={!granel} onChange={() => setTipoVenda('UNIDADE')} />
            Por unidade
          </label>
          <label>
            <input type="radio" name="tipoVenda" checked={granel} onChange={() => setTipoVenda('GRANEL')} />
            A granel (por kg)
          </label>
        </fieldset>
      )}
      <div className="linha-campos">
        <div className="campo">
          <label htmlFor="p-preco">{granel ? 'Preço por kg (R$)' : 'Preço (R$)'}</label>
          <input id="p-preco" inputMode="decimal" value={preco} onChange={(e) => setPreco(e.target.value)} placeholder="0,00" required />
        </div>
        <div className="campo">
          <label htmlFor="p-minimo">{granel ? 'Estoque mínimo (kg)' : 'Estoque mínimo (un.)'}</label>
          <input id="p-minimo" inputMode="decimal" value={minimo} onChange={(e) => setMinimo(e.target.value)} />
          {granel && paraUnidadeBase(minimo, 'GRANEL') !== null && (
            <p className="campo__dica">= {formatarQuantidade(paraUnidadeBase(minimo, 'GRANEL') as number, 'GRANEL')}</p>
          )}
        </div>
      </div>
      <div className="campo">
        <label htmlFor="p-categoria">Categoria</label>
        <select id="p-categoria" value={categoriaId} onChange={(e) => setCategoriaId(e.target.value ? Number(e.target.value) : '')} required>
          <option value="">Escolha</option>
          {categorias.map((c) => <option key={c.id} value={c.id}>{c.nome}</option>)}
        </select>
      </div>
      <div className="campo">
        <label htmlFor="p-codigo">Código de barras (opcional)</label>
        <input id="p-codigo" inputMode="numeric" value={codigo} onChange={(e) => setCodigo(e.target.value.replace(/\D/g, ''))}
          aria-invalid={codigoComErro} aria-describedby="p-codigo-dica" maxLength={14} />
        <p id="p-codigo-dica" className={codigoComErro ? 'campo__erro' : 'campo__dica'}>
          {codigoComErro ? 'Código inválido: o último dígito não confere.' : 'Use o leitor ou digite os números da embalagem.'}
        </p>
      </div>
      <div className="campo">
        <label htmlFor="p-especie">Para</label>
        <select id="p-especie" value={especie} onChange={(e) => setEspecie(e.target.value as Especie | '')}>
          <option value="">Cães e gatos</option>
          <option value="CAO">Cães</option>
          <option value="GATO">Gatos</option>
        </select>
      </div>
      <div className="campo">
        <label htmlFor="p-descricao">Descrição (opcional)</label>
        <input id="p-descricao" value={descricao} onChange={(e) => setDescricao(e.target.value)} maxLength={500} />
      </div>
      <label className="checkbox">
        <input type="checkbox" checked={controlaValidade} onChange={(e) => setControlaValidade(e.target.checked)} />
        Controla lote e validade (remédios, vermífugos)
      </label>
      <label className="checkbox">
        <input type="checkbox" checked={exigeReceita} onChange={(e) => setExigeReceita(e.target.checked)} />
        Exige receita da veterinária
      </label>
      {exigeReceita && (
        <label className="checkbox">
          <input type="checkbox" checked={controlado} onChange={(e) => setControlado(e.target.checked)} />
          Controlado (só com a receita registrada no sistema)
        </label>
      )}
      {inicial && (
        <label className="checkbox">
          <input type="checkbox" checked={ativo} onChange={(e) => setAtivo(e.target.checked)} />
          Ativo (aparece na vitrine e no balcão)
        </label>
      )}
      {erro && <p role="alert" className="alerta">{erro}</p>}
      <button type="submit" className="botao" disabled={salvando}>{salvando ? 'Salvando…' : 'Salvar produto'}</button>
    </form>
  );
}
