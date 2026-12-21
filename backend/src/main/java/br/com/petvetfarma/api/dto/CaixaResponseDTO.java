package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusCaixa;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Situação do caixa. {@code dinheiroEsperado} = abertura + vendas em dinheiro + suprimentos − sangrias.
 * {@code taxas} e {@code liquido} (total − taxas) só para o dono.
 */
public record CaixaResponseDTO(
        Long id,
        StatusCaixa status,
        String abertoPor,
        LocalDateTime abertoEm,
        BigDecimal valorAbertura,
        long quantidadeVendas,
        BigDecimal totalVendas,
        List<ResumoFormaDTO> porForma,
        BigDecimal suprimentos,
        BigDecimal sangrias,
        BigDecimal dinheiroEsperado,
        BigDecimal taxas,
        BigDecimal liquido,
        List<LancamentoCaixaResponseDTO> lancamentos,
        String fechadoPor,
        LocalDateTime fechadoEm,
        BigDecimal valorContado,
        BigDecimal diferenca,
        String justificativa
) {
}
