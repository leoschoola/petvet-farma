package br.com.petvetfarma.api.dto;

import java.util.List;

/** Detalhe do estoque de um produto: saldo, lotes e as últimas movimentações do livro-razão. */
public record EstoqueProdutoDTO(
        ProdutoResponseDTO produto,
        long saldo,
        List<LoteResponseDTO> lotes,
        List<MovimentacaoResponseDTO> movimentacoes
) {
}
