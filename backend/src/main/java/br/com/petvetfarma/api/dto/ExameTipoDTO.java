package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

public record ExameTipoDTO(
        Long id, String nome, BigDecimal preco
) {
}
