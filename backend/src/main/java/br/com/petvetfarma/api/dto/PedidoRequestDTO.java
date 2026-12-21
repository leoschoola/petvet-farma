package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoPedido;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Pedido da loja online. Entrega: paga tudo agora, frete fixo. Retirada: paga 20% de sinal agora e o
 * resto na loja, até o fim do dia escolhido. O preço vem sempre do servidor, nunca do front.
 */
public record PedidoRequestDTO(
        @NotNull(message = "escolha entrega ou retirada na loja")
        TipoPedido tipo,
        @NotEmpty(message = "o carrinho está vazio")
        @Size(max = 50, message = "no máximo 50 itens por pedido")
        List<@Valid @NotNull(message = "item vazio") ItemPedidoRequestDTO> itens,
        LocalDate dataRetirada,
        Boolean usarCredito,
        @Valid
        PagamentoOnlineDTO pagamento
) {
}
