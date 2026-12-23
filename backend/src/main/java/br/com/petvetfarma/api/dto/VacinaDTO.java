package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVacina;
import java.time.LocalDate;

/** Uma dose na carteira de vacinas. */
public record VacinaDTO(
        Long id, TipoVacina tipo, String nome, LocalDate aplicadaEm, LocalDate proximaDose, String lote, boolean naLoja,
        String registradoPor
) {
}
