package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Comprovante da venda. {@code taxaPercentual} e {@code taxaValor} só para o dono (null para os outros). */
public record VendaResponseDTO(
        Long id,
        Long caixaId,
        LocalDateTime criadoEm,
        String vendedor,
        Long clienteId,
        String cliente,
        List<ItemVendaResponseDTO> itens,
        BigDecimal subtotal,
        BigDecimal desconto,
        BigDecimal total,
        FormaPagamento formaPagamento,
        int parcelas,
        BigDecimal valorRecebido,
        BigDecimal troco,
        BigDecimal taxaPercentual,
        BigDecimal taxaValor
) {
}
