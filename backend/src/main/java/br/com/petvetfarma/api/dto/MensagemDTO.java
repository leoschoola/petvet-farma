package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.StatusMensagem;
import br.com.petvetfarma.api.model.TipoMensagem;

import java.time.LocalDateTime;

public record MensagemDTO(
        Long id, Long clienteId, String cliente, TipoMensagem tipo, String texto, StatusMensagem status, int tentativas,
        /** Por que falhou ou foi cancelada. */
        String motivo,
        LocalDateTime criadoEm, LocalDateTime enviadaEm,
        /** Falhou e ainda está no prazo. */
        boolean podeReenviar
) {
}
