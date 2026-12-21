package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** O dinheiro contado na gaveta. Se não bater com o esperado, a justificativa é obrigatória. */
public record FecharCaixaRequestDTO(
        @NotNull(message = "informe quanto dinheiro foi contado")
        @DecimalMin(value = "0.00", message = "o valor não pode ser negativo")
        @Digits(integer = 10, fraction = 2, message = "valor com no máximo 2 casas decimais")
        BigDecimal valorContado,
        @Size(max = 200, message = "no máximo 200 caracteres")
        String justificativa
) {
}
