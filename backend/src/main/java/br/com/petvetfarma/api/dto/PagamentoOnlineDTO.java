package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.MetodoPagamentoOnline;
import jakarta.validation.constraints.NotNull;

/**
 * Pagamento simulado: nenhum dado de cartão é enviado. {@code simularRecusa} existe só para a demo
 * mostrar o caminho do pagamento recusado; o gateway fake é o único que olha.
 */
public record PagamentoOnlineDTO(
        @NotNull(message = "escolha Pix ou cartão")
        MetodoPagamentoOnline metodo,
        Boolean simularRecusa
) {
}
