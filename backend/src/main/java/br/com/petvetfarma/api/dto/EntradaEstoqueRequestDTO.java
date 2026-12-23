package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoMovimentacao;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Entrada no estoque: chegada de mercadoria ({@code ENTRADA}, padrão) ou sobra achada no inventário
 * ({@code AJUSTE_POSITIVO}, com motivo). {@code quantidade} na unidade base: unidades, ou GRAMAS no granel
 * (o front converte 15 kg em 15000). Lote e validade são obrigatórios se o produto controla validade.
 */
public record EntradaEstoqueRequestDTO(
        @NotNull Long produtoId,
        TipoMovimentacao tipo,
        @NotNull @Positive @Max(value = 10_000_000, message = "quantidade grande demais, confira") Long quantidade,
        @Size(max = 40) String lote,
        LocalDate validade,
        @DecimalMin("0.00") @Digits(integer = 10, fraction = 2) BigDecimal custoUnitario,
        @Size(max = 200) String motivo
) {
}
