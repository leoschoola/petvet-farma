package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;

/** Linha da receita como a veterinária vê. */
public record PrescricaoDTO(
        Long id, Long produtoId, String produto, TipoVenda tipoVenda, boolean controlado, long quantidade, String posologia,
        String numeroNotificacao
) {
}
