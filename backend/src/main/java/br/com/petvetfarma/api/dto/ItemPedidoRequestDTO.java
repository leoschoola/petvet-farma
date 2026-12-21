package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** @param quantidade unidades, ou gramas no granel */
public record ItemPedidoRequestDTO(
        @NotNull(message = "informe o produto")
        Long produtoId,
        @NotNull(message = "informe a quantidade")
        @Positive(message = "a quantidade precisa ser maior que zero")
        @Max(value = 100_000, message = "quantidade grande demais para a loja online")
        Long quantidade
) {
}
