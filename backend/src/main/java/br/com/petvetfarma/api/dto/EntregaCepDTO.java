package br.com.petvetfarma.api.dto;

import java.math.BigDecimal;

/** Resposta de "entregam no meu CEP?". {@code frete} é null quando não atende. */
public record EntregaCepDTO(String cep, boolean atende, String regiao, BigDecimal frete) {
}
