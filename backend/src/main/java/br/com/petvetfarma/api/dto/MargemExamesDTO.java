package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Margem dos exames conferidos no período (pela data do atendimento). */
public record MargemExamesDTO(
        LocalDate de, LocalDate ate, long quantidade, BigDecimal cobrado, BigDecimal custo, BigDecimal margem,
        List<MargemParceiroDTO> porParceiro
) {
}
