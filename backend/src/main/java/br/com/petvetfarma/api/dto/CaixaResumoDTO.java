package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusCaixa;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Linha do histórico de caixas (tela do dono). */
public record CaixaResumoDTO(Long id, StatusCaixa status, LocalDateTime abertoEm, String abertoPor,
                             LocalDateTime fechadoEm, BigDecimal diferenca) {
}
