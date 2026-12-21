package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusPedido;
import br.com.petvetfarma.api.model.TipoPedido;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record PedidoResumoDTO(Long id, TipoPedido tipo, StatusPedido status, String statusDescricao, String cliente,
                              BigDecimal total, BigDecimal restante, LocalDate dataRetirada, LocalDateTime criadoEm) {
}
