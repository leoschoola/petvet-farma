package br.com.petvetfarma.api.dto;

import java.time.LocalDate;

/** Cliente que comprava ou trazia o pet e parou de vir. */
public record ClienteSumidoDTO(
        Long clienteId, String cliente, String telefone, LocalDate ultimaVisita, long dias, boolean aceitaWhatsapp,
        /** Já existe mensagem para esta ausência e esta faixa (30, 60 ou 90 dias). */
        boolean avisado,
        /** Texto sugerido, também para a equipe mandar à mão pelo link do WhatsApp. */
        String mensagem
) {
}
