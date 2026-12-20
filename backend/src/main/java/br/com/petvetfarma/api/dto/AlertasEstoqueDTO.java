package br.com.petvetfarma.api.dto;

import java.util.List;

public record AlertasEstoqueDTO(List<AlertaValidadeDTO> validade, List<EstoqueItemDTO> reposicao) {
}
