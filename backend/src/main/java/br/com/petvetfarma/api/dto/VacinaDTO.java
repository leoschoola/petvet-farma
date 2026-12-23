package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVacina;
import java.time.LocalDate;

/** Uma dose na carteira de vacinas. */
public record VacinaDTO(
        Long id, TipoVacina tipo, String nome, LocalDate aplicadaEm, LocalDate proximaDose, String lote, boolean naLoja,
        String registradoPor,
        /** Dose que ainda gera lembrete: a mais recente do grupo, sem contar as anuladas. */
        boolean vigente,
        /** Preenchido quando o registro foi anulado. */
        String motivoAnulacao
) {
}
