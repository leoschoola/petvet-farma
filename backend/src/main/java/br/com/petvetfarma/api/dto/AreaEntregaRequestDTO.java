package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AreaEntregaRequestDTO(@NotBlank(message = "informe a região") @Size(max = 80) String regiao) {
}
