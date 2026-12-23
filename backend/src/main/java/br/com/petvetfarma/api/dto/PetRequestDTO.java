package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Sexo;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** A espécie não vem no pedido: ela é a da raça escolhida. */
public record PetRequestDTO(
        @NotBlank @Size(max = 60) String nome,
        @NotNull Long racaId,
        @NotNull Sexo sexo,
        @NotNull @PastOrPresent(message = "a data de nascimento não pode ser no futuro") LocalDate dataNascimento,
        Boolean castrado
) {
    // Boolean (e não boolean): campo ausente no JSON vira null, tratado como "não".
    // Com o tipo primitivo, o Jackson 3 recusaria o corpo inteiro.
}
