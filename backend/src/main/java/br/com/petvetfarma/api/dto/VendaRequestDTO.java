package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.TipoDesconto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Venda do balcão. Cliente é opcional (venda sem identificação). Desconto em R$ (VALOR) ou %
 * (PERCENTUAL). Parcelas só no crédito; valor recebido só no dinheiro.
 */
public record VendaRequestDTO(
        Long clienteId,
        @NotEmpty(message = "a venda precisa de pelo menos um item")
        @Size(max = 100, message = "no máximo 100 itens por venda")
        List<@Valid @NotNull(message = "item vazio") ItemVendaRequestDTO> itens,
        TipoDesconto descontoTipo,
        @Digits(integer = 10, fraction = 2, message = "desconto com no máximo 2 casas decimais")
        BigDecimal descontoValor,
        @NotNull(message = "informe a forma de pagamento")
        FormaPagamento formaPagamento,
        @Min(value = 1, message = "parcelas vão de 1 a 12")
        @Max(value = 12, message = "parcelas vão de 1 a 12")
        Integer parcelas,
        @Digits(integer = 10, fraction = 2, message = "valor com no máximo 2 casas decimais")
        BigDecimal valorRecebido
) {
}
