package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoLancamentoCaixa;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record LancamentoCaixaRequestDTO(
        @NotNull(message = "informe o tipo: SANGRIA ou SUPRIMENTO")
        TipoLancamentoCaixa tipo,
        @NotNull(message = "informe o valor")
        @DecimalMin(value = "0.01", message = "o valor precisa ser maior que zero")
        @Digits(integer = 10, fraction = 2, message = "valor com no máximo 2 casas decimais")
        BigDecimal valor,
        @NotBlank(message = "informe o motivo")
        @Size(max = 200, message = "no máximo 200 caracteres")
        String motivo
) {
}
