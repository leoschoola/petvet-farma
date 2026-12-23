package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Anula um registro de vacina feito por engano. */
public record AnularVacinaRequestDTO(
        @NotBlank(message = "diga por que o registro está errado") @Size(max = 200) String motivo
) {
}
