package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

public record MargemParceiroDTO(
        String parceiro, long quantidade, BigDecimal cobrado, BigDecimal custo, BigDecimal margem
) {
}
