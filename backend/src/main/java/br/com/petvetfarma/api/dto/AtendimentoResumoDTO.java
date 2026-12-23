package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusAtendimento;
import br.com.petvetfarma.api.model.TipoAtendimento;
import java.time.LocalDateTime;

/** Linha do histórico. Sem o conteúdo clínico: só o que identifica o atendimento. */
public record AtendimentoResumoDTO(
        Long id, Long petId, String pet, String tutor, TipoAtendimento tipo, StatusAtendimento status, String veterinaria,
        String queixa, LocalDateTime iniciadoEm, LocalDateTime assinadoEm,
        /** Termo já usado neste atendimento (cada termo serve para um procedimento só). */
        Long termoId
) {
}
