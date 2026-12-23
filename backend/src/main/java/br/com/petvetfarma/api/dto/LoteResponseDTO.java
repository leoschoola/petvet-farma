package br.com.petvetfarma.api.dto;

import java.time.LocalDate;

public record LoteResponseDTO(Long id, String codigo, LocalDate validade, long quantidade) {
}
