package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Adendo a um atendimento assinado. */
public record AdendoRequestDTO(
        @NotBlank(message = "escreva o adendo") @Size(max = 2000) String texto
) {
}
