package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoLancamentoCaixa;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record LancamentoCaixaResponseDTO(Long id, TipoLancamentoCaixa tipo, BigDecimal valor, String motivo,
                                         String usuario, LocalDateTime criadoEm) {
}
