import { createContext, useCallback, useContext, useEffect, useMemo, useState, type ReactNode } from 'react';
import type { Produto, TipoVenda } from '../api/tipos';

/**
 * Carrinho da loja online. Fica só no navegador (localStorage): o servidor só fica sabendo
 * na hora de fechar o pedido, e aí recalcula tudo com o preço e o estoque dele.
 */
export interface ItemCarrinho {
  produtoId: number;
  nome: string;
  preco: number;
  tipoVenda: TipoVenda;
  /** Unidades, ou gramas no granel. */
  quantidade: number;
}

interface CarrinhoValor {
  itens: ItemCarrinho[];
  quantidadeItens: number;
  adicionar: (produto: Produto, quantidade?: number) => void;
  alterar: (produtoId: number, quantidade: number) => void;
  remover: (produtoId: number) => void;
  limpar: () => void;
}

const CHAVE = 'petvet_carrinho';
const Contexto = createContext<CarrinhoValor | null>(null);

function ler(): ItemCarrinho[] {
  try {
    const salvo = JSON.parse(localStorage.getItem(CHAVE) ?? '[]');
    return Array.isArray(salvo) ? salvo : [];
  } catch {
    return [];
  }
}

export function CarrinhoProvider({ children }: { children: ReactNode }) {
  const [itens, setItens] = useState<ItemCarrinho[]>(ler);

  useEffect(() => {
    try {
      localStorage.setItem(CHAVE, JSON.stringify(itens));
    } catch {
      // navegador sem armazenamento: o carrinho vive só nesta aba
    }
  }, [itens]);

  const adicionar = useCallback((produto: Produto, quantidade?: number) => {
    const qtd = quantidade ?? (produto.tipoVenda === 'GRANEL' ? 1000 : 1);
    setItens((atual) => {
      const existe = atual.find((i) => i.produtoId === produto.id);
      if (existe) return atual.map((i) => (i.produtoId === produto.id ? { ...i, quantidade: i.quantidade + qtd } : i));
      return [...atual, { produtoId: produto.id, nome: produto.nome, preco: produto.preco, tipoVenda: produto.tipoVenda, quantidade: qtd }];
    });
  }, []);
  const alterar = useCallback((produtoId: number, quantidade: number) => {
    setItens((atual) => atual.map((i) => (i.produtoId === produtoId ? { ...i, quantidade } : i)));
  }, []);
  const remover = useCallback((produtoId: number) => setItens((atual) => atual.filter((i) => i.produtoId !== produtoId)), []);
  const limpar = useCallback(() => setItens([]), []);

  const valor = useMemo(() => ({ itens, quantidadeItens: itens.length, adicionar, alterar, remover, limpar }),
    [itens, adicionar, alterar, remover, limpar]);
  return <Contexto.Provider value={valor}>{children}</Contexto.Provider>;
}

export function useCarrinho(): CarrinhoValor {
  const valor = useContext(Contexto);
  if (!valor) throw new Error('useCarrinho precisa estar dentro de <CarrinhoProvider>');
  return valor;
}
