package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.MetodoPagamentoOnline;
import br.com.petvetfarma.api.model.StatusPedido;
import br.com.petvetfarma.api.model.TipoPedido;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Pedido com a linha do tempo. {@code proximoStatus} é o próximo passo da entrega (para o botão da
 * equipe). {@code retiradaTaxaValor} só para o dono, como nas vendas.
 */
public record PedidoResponseDTO(
        Long id,
        TipoPedido tipo,
        StatusPedido status,
        String statusDescricao,
        String cliente,
        List<ItemPedidoResponseDTO> itens,
        BigDecimal subtotal,
        BigDecimal frete,
        BigDecimal total,
        BigDecimal sinal,
        BigDecimal restante,
        BigDecimal creditoUsado,
        BigDecimal pagoOnline,
        MetodoPagamentoOnline metodoOnline,
        LocalDate dataRetirada,
        String enderecoEntrega,
        List<EventoPedidoDTO> eventos,
        StatusPedido proximoStatus,
        boolean podeCancelar,
        FormaPagamento retiradaForma,
        BigDecimal retiradaValor,
        BigDecimal retiradaTroco,
        BigDecimal retiradaTaxaValor,
        LocalDateTime criadoEm
) {
}
