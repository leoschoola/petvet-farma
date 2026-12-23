package br.com.petvetfarma.api.model;

import java.time.Duration;

/** Por que a loja está escrevendo para o cliente. Cada tipo tem um prazo: depois dele, a mensagem perde o sentido. */
public enum TipoMensagem {
    PEDIDO(Duration.ofHours(2), false),
    VACINA(Duration.ofDays(2), true),
    SUMIDO(Duration.ofDays(2), true);

    private final Duration validade;
    private final boolean soEmHorarioComercial;

    TipoMensagem(Duration validade, boolean soEmHorarioComercial) {
        this.validade = validade;
        this.soEmHorarioComercial = soEmHorarioComercial;
    }

    public Duration getValidade() { return validade; }

    /** Andamento do pedido sai na hora; lembrete e convite respeitam o horário da loja. */
    public boolean isSoEmHorarioComercial() { return soEmHorarioComercial; }
}
