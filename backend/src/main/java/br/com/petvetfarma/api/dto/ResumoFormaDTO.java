package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;

import java.math.BigDecimal;

/** Vendas de uma forma de pagamento no caixa. {@code taxas} só para o dono (null para os outros). */
public record ResumoFormaDTO(FormaPagamento forma, long quantidade, BigDecimal total, BigDecimal taxas) {
}
