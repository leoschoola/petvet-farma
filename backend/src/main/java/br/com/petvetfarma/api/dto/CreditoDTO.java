package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Saldo de crédito na loja e o extrato que explica o saldo. */
public record CreditoDTO(BigDecimal saldo, List<Lancamento> extrato) {

    public record Lancamento(BigDecimal valor, String motivo, Long pedidoId, LocalDateTime em) {
    }
}
