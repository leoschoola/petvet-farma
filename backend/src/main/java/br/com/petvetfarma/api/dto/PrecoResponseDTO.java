package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

/** Quanto custa uma quantidade (unidades, ou gramas no granel). */
public record PrecoResponseDTO(Long produtoId, long quantidade, BigDecimal total) {
}
