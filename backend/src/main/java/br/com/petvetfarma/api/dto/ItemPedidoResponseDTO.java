package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;

import java.math.BigDecimal;

public record ItemPedidoResponseDTO(Long produtoId, String nome, TipoVenda tipoVenda, long quantidade,
                                    BigDecimal precoUnitario, BigDecimal total) {
}
