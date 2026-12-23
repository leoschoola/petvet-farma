package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVacina;
import java.time.LocalDate;

/** Lembrete: a próxima dose de uma vacina vence até a data pedida (ou já venceu). */
public record VacinaProximaDTO(
        Long vacinaId, Long petId, String pet, String tutor, String tutorTelefone, TipoVacina tipo, String nome,
        LocalDate proximaDose, boolean atrasada
) {
}
