package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;

import java.time.LocalDate;

/** Uma linha da tela de estoque: produto, saldo e situação. */
public record EstoqueItemDTO(
        Long produtoId,
        String nome,
        String categoria,
        TipoVenda tipoVenda,
        long saldo,
        long estoqueMinimo,
        boolean abaixoDoMinimo,
        LocalDate proximaValidade,
        boolean ativo
) {
}
