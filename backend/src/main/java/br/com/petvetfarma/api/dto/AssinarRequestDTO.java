package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotNull;

/** Assinar o atendimento na versão que a veterinária está vendo. */
public record AssinarRequestDTO(
        @NotNull(message = "versão do rascunho ausente: recarregue a página") Long versao
) {
}
