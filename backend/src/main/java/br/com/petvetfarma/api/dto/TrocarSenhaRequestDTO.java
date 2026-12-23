package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.validacao.Senha;
import jakarta.validation.constraints.NotBlank;

public record TrocarSenhaRequestDTO(@NotBlank String senhaAtual, @NotBlank @Senha String novaSenha) {
}
