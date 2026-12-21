package br.com.petvetfarma.api.dto;

import java.time.LocalDateTime;
import java.util.List;

public record NotificacaoDTO(long naoLidas, List<Aviso> avisos) {

    public record Aviso(Long id, String texto, Long pedidoId, boolean lida, LocalDateTime em) {
    }
}
