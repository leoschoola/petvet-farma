package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Linha da lista de vendas do caixa. */
public record VendaResumoDTO(Long id, LocalDateTime criadoEm, String vendedor, String cliente, BigDecimal total,
                             FormaPagamento formaPagamento, int parcelas) {
}
