package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Linha da receita. {@code quantidade} na unidade base do produto. */
public record PrescricaoRequestDTO(
        @NotNull(message = "escolha o produto") Long produtoId,
        @NotNull(message = "informe a quantidade") @Positive(message = "a quantidade precisa ser maior que zero")
        @Max(value = 100_000, message = "quantidade grande demais, confira") Long quantidade,
        @NotBlank(message = "informe como usar (posologia)") @Size(max = 300) String posologia,
        @Size(max = 30) String numeroNotificacao
) {
}
