package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/**
 * @param quantidade unidades, ou gramas no granel
 * @param receitaConferida obrigatório (true) para produto que exige receita
 */
public record ItemVendaRequestDTO(
        @NotNull(message = "informe o produto")
        Long produtoId,
        @NotNull(message = "informe a quantidade")
        @Positive(message = "a quantidade precisa ser maior que zero")
        @Max(value = 10_000_000, message = "quantidade grande demais, confira")
        Long quantidade,
        Boolean receitaConferida,
        /** Receita da veterinária no sistema (obrigatória para remédio controlado). */
        Long prescricaoItemId
) {
}
