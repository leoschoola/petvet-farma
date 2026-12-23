package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

/** O que o cliente perde ao excluir o cadastro. */
public record PreviaExclusaoDTO(BigDecimal creditoPerdido) {
}
