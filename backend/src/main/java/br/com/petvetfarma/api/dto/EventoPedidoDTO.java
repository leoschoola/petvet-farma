package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusPedido;

import java.time.LocalDateTime;

public record EventoPedidoDTO(StatusPedido status, String descricao, LocalDateTime em) {
}
