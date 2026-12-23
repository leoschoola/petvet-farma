package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;

import java.math.BigDecimal;

public record ItemVendaResponseDTO(Long produtoId, String nome, TipoVenda tipoVenda, long quantidade,
                                   BigDecimal precoUnitario, BigDecimal total, boolean receitaConferida) {
}
