package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.Perfil;

/** Quem está logado (ou um membro da equipe). clienteId só existe para o perfil CLIENTE. */
public record UsuarioResponseDTO(
        Long id,
        String nome,
        String email,
        Perfil perfil,
        String crmv,
        boolean ativo,
        Long clienteId
) {
}
