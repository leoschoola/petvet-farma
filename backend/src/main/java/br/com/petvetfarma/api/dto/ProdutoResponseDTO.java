package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.model.TipoVenda;

import java.math.BigDecimal;

/**
 * Produto como o catálogo mostra. Não traz custo nem quantidade exata:
 * o catálogo é público, e isso é informação interna da loja.
 */
public record ProdutoResponseDTO(
        Long id,
        String nome,
        String descricao,
        CategoriaResponseDTO categoria,
        String codigoBarras,
        Especie especie,
        TipoVenda tipoVenda,
        BigDecimal preco,
        boolean exigeReceita,
        boolean controlaValidade,
        long estoqueMinimo,
        boolean ativo,
        boolean temImagem,
        boolean disponivel
) {
}
