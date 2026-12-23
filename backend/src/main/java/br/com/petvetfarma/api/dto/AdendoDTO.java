package br.com.petvetfarma.api.dto;

import java.time.LocalDateTime;

public record AdendoDTO(
        Long id, String texto, String autora, String crmv, LocalDateTime criadoEm
) {
}
