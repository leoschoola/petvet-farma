package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Perfil;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MembroEquipeRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Size(min = 8, max = 72, message = "a senha precisa ter de 8 a 72 caracteres") String senha,
        @NotNull Perfil perfil,
        @Size(max = 20) String crmv
) {
}
