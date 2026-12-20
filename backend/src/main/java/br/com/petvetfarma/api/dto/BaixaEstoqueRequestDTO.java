package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoMovimentacao;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * Saída que não é venda: ajuste de inventário ou perda (vencido, quebrado). Motivo obrigatório.
 * Sem {@code loteId}, a baixa segue FEFO (o que vence antes sai primeiro).
 */
public record BaixaEstoqueRequestDTO(
        @NotNull Long produtoId,
        @NotNull @Positive @Max(value = 10_000_000, message = "quantidade grande demais, confira") Long quantidade,
        @NotNull TipoMovimentacao tipo,
        Long loteId,
        @NotBlank @Size(max = 200) String motivo
) {
}
