package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoAtendimento;
import jakarta.validation.constraints.NotNull;

/** Abrir um atendimento (rascunho). */
public record NovoAtendimentoRequestDTO(
        @NotNull(message = "escolha o tipo de atendimento") TipoAtendimento tipo
) {
}
