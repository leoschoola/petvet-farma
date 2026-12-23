package br.com.petvetfarma.api.dto;

import jakarta.validation.constraints.Size;

/** Alergias, problemas ativos, uso contínuo e pendências. Vazio = nada registrado. */
public record FichaClinicaRequestDTO(
        @Size(max = 500) String alergias,
        @Size(max = 500) String problemasAtivos,
        @Size(max = 500) String usoContinuo,
        @Size(max = 500) String pendencias,
        /** A que a tela leu; ausente quando o pet ainda não tinha ficha. */
        Long versao
) {
}
