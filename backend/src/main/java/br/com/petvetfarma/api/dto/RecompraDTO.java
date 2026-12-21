package br.com.petvetfarma.api.dto;

import java.time.LocalDate;

/** Um produto do "comprar de novo": quando foi a última compra e quantas vezes comprou. */
public record RecompraDTO(ProdutoResponseDTO produto, LocalDate ultimaCompra, long vezes) {
}
