package br.com.petvetfarma.api.mapper;

import br.com.petvetfarma.api.dto.CaixaResumoDTO;
import br.com.petvetfarma.api.dto.ItemVendaResponseDTO;
import br.com.petvetfarma.api.dto.LancamentoCaixaResponseDTO;
import br.com.petvetfarma.api.dto.TaxaCartaoDTO;
import br.com.petvetfarma.api.dto.VendaResponseDTO;
import br.com.petvetfarma.api.dto.VendaResumoDTO;
import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.CaixaLancamento;
import br.com.petvetfarma.api.model.TaxaCartao;
import br.com.petvetfarma.api.model.Venda;
import br.com.petvetfarma.api.model.VendaItem;
import org.springframework.stereotype.Component;

@Component
public class VendaMapper {

    /** @param mostrarTaxa só o dono vê quanto a maquininha cobrou */
    public VendaResponseDTO paraResponse(Venda v, boolean mostrarTaxa) {
        return new VendaResponseDTO(v.getId(), v.getCaixa().getId(), v.getCriadoEm(), v.getVendedor().getNome(),
                v.getCliente() == null ? null : v.getCliente().getId(),
                v.getCliente() == null ? null : v.getCliente().getNome(),
                v.getItens().stream().map(this::paraResponse).toList(),
                v.getSubtotal(), v.getDesconto(), v.getTotal(), v.getFormaPagamento(), v.getParcelas(),
                v.getValorRecebido(), v.getTroco(),
                mostrarTaxa ? v.getTaxaPercentual() : null, mostrarTaxa ? v.getTaxaValor() : null);
    }

    public ItemVendaResponseDTO paraResponse(VendaItem i) {
        return new ItemVendaResponseDTO(i.getProduto().getId(), i.getProduto().getNome(), i.getProduto().getTipoVenda(),
                i.getQuantidade(), i.getPrecoUnitario(), i.getTotal(), i.isReceitaConferida());
    }

    public VendaResumoDTO paraResumo(Venda v) {
        return new VendaResumoDTO(v.getId(), v.getCriadoEm(), v.getVendedor().getNome(),
                v.getCliente() == null ? null : v.getCliente().getNome(), v.getTotal(), v.getFormaPagamento(),
                v.getParcelas());
    }

    public LancamentoCaixaResponseDTO paraResponse(CaixaLancamento l) {
        return new LancamentoCaixaResponseDTO(l.getId(), l.getTipo(), l.getValor(), l.getMotivo(),
                l.getUsuario().getNome(), l.getCriadoEm());
    }

    public CaixaResumoDTO paraResumo(Caixa c) {
        return new CaixaResumoDTO(c.getId(), c.getStatus(), c.getAbertoEm(), c.getAbertoPor().getNome(),
                c.getFechadoEm(), c.getDiferenca());
    }

    public TaxaCartaoDTO paraDto(TaxaCartao t) {
        return new TaxaCartaoDTO(t.getForma(), t.getParcelas(), t.getPercentual());
    }
}
