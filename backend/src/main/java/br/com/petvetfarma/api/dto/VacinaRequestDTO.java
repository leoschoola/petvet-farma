package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVacina;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** Registrar uma dose. {@code proximaDose} vazia = intervalo padrão da vacina.
 * {@code naLoja} false = dose aplicada em outro lugar, registrada para o lembrete funcionar. */
public record VacinaRequestDTO(
        @NotNull(message = "escolha a vacina") TipoVacina tipo,
        @NotNull(message = "informe a data da aplicação") LocalDate aplicadaEm,
        LocalDate proximaDose,
        @Size(max = 40) String lote,
        Boolean naLoja
) {
}
