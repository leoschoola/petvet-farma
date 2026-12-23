import { API_BASE_URL, requisicao, USAR_MOCK } from './config';
import { imagemMock } from './mock/imagens';
import type {
  AlertasEstoque, BaixaPedido, Categoria, EntradaPedido, EstoqueItem, EstoqueProduto, Produto, ProdutoPedido,
} from './tipos';

export function listarCategorias(): Promise<Categoria[]> {
  return requisicao('/categorias');
}

export function buscarProdutos(busca = '', categoriaId: number | null = null, incluirInativos = false): Promise<Produto[]> {
  const q = new URLSearchParams({ busca });
  if (categoriaId) q.set('categoriaId', String(categoriaId));
  if (incluirInativos) q.set('incluirInativos', 'true');
  return requisicao(`/produtos?${q}`);
}

export function buscarProduto(id: number): Promise<Produto> {
  return requisicao(`/produtos/${id}`);
}

export function cadastrarProduto(pedido: ProdutoPedido): Promise<Produto> {
  return requisicao('/produtos', { method: 'POST', body: JSON.stringify(pedido) });
}

export function atualizarProduto(id: number, pedido: ProdutoPedido): Promise<Produto> {
  return requisicao(`/produtos/${id}`, { method: 'PUT', body: JSON.stringify(pedido) });
}

/** Multipart: o navegador monta o corpo e o Content-Type com o "boundary". */
export function enviarImagem(id: number, arquivo: File): Promise<void> {
  const corpo = new FormData();
  corpo.append('arquivo', arquivo);
  return requisicao(`/produtos/${id}/imagem`, { method: 'PUT', body: corpo });
}

/** URL da foto. O parâmetro v muda quando a foto muda, para o navegador não mostrar a antiga do cache. */
export function urlImagem(id: number, versao = ''): string {
  if (USAR_MOCK) return imagemMock(id) ?? '';
  return `${API_BASE_URL}/produtos/${id}/imagem${versao ? `?v=${encodeURIComponent(versao)}` : ''}`;
}

export function listarEstoque(busca = ''): Promise<EstoqueItem[]> {
  return requisicao(`/estoque?busca=${encodeURIComponent(busca)}`);
}

export function detalharEstoque(produtoId: number): Promise<EstoqueProduto> {
  return requisicao(`/estoque/produtos/${produtoId}`);
}

export function alertasEstoque(dias = 30): Promise<AlertasEstoque> {
  return requisicao(`/estoque/alertas?dias=${dias}`);
}

export function registrarEntrada(pedido: EntradaPedido): Promise<EstoqueProduto> {
  return requisicao('/estoque/entradas', { method: 'POST', body: JSON.stringify(pedido) });
}

export function registrarBaixa(pedido: BaixaPedido): Promise<EstoqueProduto> {
  return requisicao('/estoque/baixas', { method: 'POST', body: JSON.stringify(pedido) });
}
