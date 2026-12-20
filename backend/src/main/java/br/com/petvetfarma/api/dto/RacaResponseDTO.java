package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Especie;

public record RacaResponseDTO(
        Long id,
        Especie especie,
        String nome
) {
}
