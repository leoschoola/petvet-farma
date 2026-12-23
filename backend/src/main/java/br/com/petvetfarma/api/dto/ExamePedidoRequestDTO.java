package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotNull;

/** Exame terceirizado que a veterinária pede: qual exame e qual parceiro indica. */
public record ExamePedidoRequestDTO(
        @NotNull(message = "escolha o exame") Long exameTipoId,
        @NotNull(message = "escolha o parceiro") Long parceiroId
) {
}
