package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

/** O dono confirma quem fez o exame e quanto o parceiro cobrou. */
public record ConferirExameRequestDTO(
        @NotNull(message = "escolha o parceiro que fez o exame") Long parceiroId,
        @NotNull(message = "informe quanto o parceiro cobrou") @DecimalMin(value = "0.00", message = "o custo não pode ser negativo")
        @Digits(integer = 8, fraction = 2, message = "valor com no máximo 2 casas decimais") BigDecimal custo
) {
}
