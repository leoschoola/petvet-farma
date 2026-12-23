package br.com.petvetfarma.api.dto;

/** Começo de CEP (5 dígitos) atendido pela entrega. */
public record AreaEntregaDTO(String cepPrefixo, String regiao) {
}
