package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusTermo;
import br.com.petvetfarma.api.model.TipoTermo;
import java.time.LocalDateTime;

public record TermoDTO(
        Long id, Long petId, String pet, String tutor, TipoTermo tipo, String procedimento, String riscos, StatusTermo status,
        String responsavelNome, String testemunha1, String testemunha2, String registradoPor, LocalDateTime registradoEm
) {
}
