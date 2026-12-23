package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Clínica parceira de exames. Telefone só com dígitos (DDD + número), opcional. */
public record ParceiroRequestDTO(
        @NotBlank(message = "informe o nome do parceiro") @Size(max = 120) String nome,
        @Pattern(regexp = "^$|^\\d{10,11}$", message = "telefone com DDD, só números") String telefone
) {
}
