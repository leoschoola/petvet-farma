package br.com.petvetfarma.api.dto;

import java.time.LocalDateTime;

/**
 * Formato único de erro da API. Todo erro, de validação a falha inesperada, sai com estes quatro campos,
 * então o front só precisa ler {@code mensagem} para mostrar ao usuário.
 */
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String mensagem,
        String caminho
) {
}
