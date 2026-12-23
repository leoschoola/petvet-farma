package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusExame;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Exame como o dono vê: financeiro, sem o conteúdo clínico (gap P7). */
public record ExameDonoDTO(
        Long id, String exame, String pet, LocalDateTime data, StatusExame status, Long parceiroIndicadoId,
        String parceiroIndicado, String parceiro, BigDecimal valorCobrado, BigDecimal custo, BigDecimal margem
) {
}
