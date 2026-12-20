package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotNull;

public record AlterarAtivoRequestDTO(@NotNull Boolean ativo) {
}
