package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoMovimentacao;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** {@code custoUnitario} vem nulo para quem não é dono. */
public record MovimentacaoResponseDTO(
        Long id,
        TipoMovimentacao tipo,
        long quantidade,
        String lote,
        BigDecimal custoUnitario,
        String motivo,
        String usuario,
        LocalDateTime criadoEm
) {
}
