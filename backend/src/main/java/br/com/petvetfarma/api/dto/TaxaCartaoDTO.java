package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record TaxaCartaoDTO(
        @NotNull(message = "informe a forma: DEBITO ou CREDITO")
        FormaPagamento forma,
        @NotNull(message = "informe as parcelas")
        @Min(value = 1, message = "parcelas vão de 1 a 12")
        @Max(value = 12, message = "parcelas vão de 1 a 12")
        Integer parcelas,
        @NotNull(message = "informe o percentual")
        @DecimalMin(value = "0.00", message = "a taxa não pode ser negativa")
        @DecimalMax(value = "99.99", message = "a taxa precisa ser menor que 100%")
        @Digits(integer = 3, fraction = 2, message = "taxa com no máximo 2 casas decimais") // o teto é o @DecimalMax
        BigDecimal percentual
) {
}
