package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.NotBlank;

/** Ação sem volta: quem está logado digita a própria senha de novo. */
public record ConfirmarSenhaRequestDTO(@NotBlank String senha) {
}
