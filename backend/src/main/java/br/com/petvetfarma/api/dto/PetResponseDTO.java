package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.model.Sexo;

import java.time.LocalDate;

public record PetResponseDTO(
        Long id,
        Long clienteId,
        String nome,
        Especie especie,
        RacaResponseDTO raca,
        Sexo sexo,
        LocalDate dataNascimento,
        boolean castrado
) {
}
