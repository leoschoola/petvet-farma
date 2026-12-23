package br.com.petvetfarma.api.dto;

public record LoginResponseDTO(
        String token,
        UsuarioResponseDTO usuario
) {
}
