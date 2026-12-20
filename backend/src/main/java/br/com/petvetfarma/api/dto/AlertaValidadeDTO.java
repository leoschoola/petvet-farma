package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;

import java.time.LocalDate;

/** {@code dias} negativos = já venceu. */
public record AlertaValidadeDTO(Long produtoId, String produto, TipoVenda tipoVenda, Long loteId, String lote,
                                LocalDate validade, long dias, long quantidade) {
}
