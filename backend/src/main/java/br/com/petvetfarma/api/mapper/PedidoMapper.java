package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.EventoPedidoDTO;
import br.com.petvetfarma.api.dto.ItemPedidoResponseDTO;
import br.com.petvetfarma.api.dto.PedidoResponseDTO;
import br.com.petvetfarma.api.dto.PedidoResumoDTO;
import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.StatusPedido;
import org.springframework.stereotype.Component;

@Component
public class PedidoMapper {

    public PedidoResponseDTO paraResponse(Pedido p, boolean paraEquipe, boolean dono) {
        StatusPedido proximo = paraEquipe ? p.getStatus().proximoDaEntrega() : null;
        boolean podeCancelar = p.getStatus().podeIrPara(StatusPedido.CANCELADO);
        return new PedidoResponseDTO(p.getId(), p.getTipo(), p.getStatus(), p.getStatus().getDescricao(),
                p.getCliente().getNome(),
                p.getItens().stream().map(i -> new ItemPedidoResponseDTO(i.getProduto().getId(), i.getProduto().getNome(),
                        i.getProduto().getTipoVenda(), i.getQuantidade(), i.getPrecoUnitario(), i.getTotal())).toList(),
                p.getSubtotal(), p.getFrete(), p.getTotal(), p.getSinal(),
                p.getSinal() == null ? null : p.getRestante(),
                p.getCreditoUsado(), p.getPagoOnline(), p.getMetodoOnline(), p.getDataRetirada(), p.getEnderecoEntrega(),
                p.getEventos().stream().map(e -> new EventoPedidoDTO(e.getStatus(), e.getStatus().getDescricao(),
                        e.getCriadoEm())).toList(),
                proximo, podeCancelar, p.getRetiradaForma(), p.getRetiradaValor(), p.getRetiradaTroco(),
                dono ? p.getRetiradaTaxaValor() : null, p.getCriadoEm());
    }

    public PedidoResumoDTO paraResumo(Pedido p) {
        return new PedidoResumoDTO(p.getId(), p.getTipo(), p.getStatus(), p.getStatus().getDescricao(),
                p.getCliente().getNome(), p.getTotal(), p.getSinal() == null ? null : p.getRestante(),
                p.getDataRetirada(), p.getCriadoEm());
    }
}
