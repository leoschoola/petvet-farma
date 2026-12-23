package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Pagamento do restante quando o cliente retira a reserva no balcão. */
public record RetiradaRequestDTO(
        @NotNull(message = "informe a forma de pagamento")
        FormaPagamento formaPagamento,
        @Min(value = 1, message = "parcelas vão de 1 a 12")
        @Max(value = 12, message = "parcelas vão de 1 a 12")
        Integer parcelas,
        @Digits(integer = 10, fraction = 2, message = "valor com no máximo 2 casas decimais")
        BigDecimal valorRecebido
) {
}
