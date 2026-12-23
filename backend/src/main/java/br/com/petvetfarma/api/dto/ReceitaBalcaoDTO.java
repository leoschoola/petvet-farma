package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Receita que o balcão vê para vender (gap P7): produto, quantidade e posologia. Sem diagnóstico. */
public record ReceitaBalcaoDTO(
        Long prescricaoItemId, Long petId, String pet, Long produtoId, String produto, TipoVenda tipoVenda, BigDecimal preco,
        boolean controlado, long quantidade, String posologia, String numeroNotificacao, String veterinaria,
        LocalDateTime emitidaEm, boolean vendida
) {
}
