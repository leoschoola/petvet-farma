package br.com.petvetfarma.api.dto;

import java.time.LocalDateTime;

public record ClienteResponseDTO(
        Long id,
        String nome,
        String cpf,
        String telefone,
        String email,
        EnderecoDTO endereco,
        boolean consentimentoWhatsapp,
        LocalDateTime consentimentoEm,
        boolean temConta
) {
}
