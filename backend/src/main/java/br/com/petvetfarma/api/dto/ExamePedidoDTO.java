package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

/** Exame pedido no atendimento. */
public record ExamePedidoDTO(
        Long id, Long exameTipoId, String exame, Long parceiroIndicadoId, String parceiroIndicado, BigDecimal valorCobrado
) {
}
