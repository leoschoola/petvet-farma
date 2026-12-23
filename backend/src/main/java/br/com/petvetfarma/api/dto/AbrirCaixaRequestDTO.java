package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** Fundo de troco que fica na gaveta ao abrir o caixa (pode ser zero). */
public record AbrirCaixaRequestDTO(
        @NotNull(message = "informe o valor de abertura")
        @DecimalMin(value = "0.00", message = "o valor não pode ser negativo")
        @Digits(integer = 10, fraction = 2, message = "valor com no máximo 2 casas decimais")
        BigDecimal valorAbertura
) {
}
