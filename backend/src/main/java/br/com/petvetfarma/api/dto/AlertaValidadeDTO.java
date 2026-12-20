package br.com.petvetfarma.api.dto;

import java.time.LocalDate;

/** {@code dias} negativos = já venceu. */
public record AlertaValidadeDTO(Long produtoId, String produto, Long loteId, String lote, LocalDate validade,
                                long dias, long quantidade) {
}
