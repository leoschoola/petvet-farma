package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Especie;
import br.com.petvetfarma.api.model.Sexo;
import java.time.LocalDate;

/** Pet como a clínica vê: com o tutor e o telefone para contato (nulo se o cadastro foi anonimizado). */
public record PetClinicaDTO(
        Long id, String nome, Especie especie, String raca, Sexo sexo, LocalDate dataNascimento, boolean castrado,
        Long tutorId, String tutor, String tutorTelefone, boolean ativo
) {
}
