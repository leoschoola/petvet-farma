package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.validacao.Senha;

import br.com.petvetfarma.api.model.Perfil;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record MembroEquipeRequestDTO(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 160) String email,
        @NotBlank @Senha String senha,
        @NotNull Perfil perfil,
        @Size(max = 20) String crmv
) {
}
