package br.com.petvetfarma.api.model;

import java.time.Duration;

/** Por que a loja está escrevendo para o cliente. Cada tipo tem um prazo: depois dele, a mensagem perde o sentido. */
public enum TipoMensagem {
    PEDIDO(Duration.ofHours(2), false),
    /** Reserva expirada: a rotina roda de madrugada, mas o cliente só deve ser avisado de dia. */
    RESERVA(Duration.ofDays(2), true),
    VACINA(Duration.ofDays(2), true),
    SUMIDO(Duration.ofDays(2), true);

    private final Duration validade;
    private final boolean soEmHorarioComercial;

    TipoMensagem(Duration validade, boolean soEmHorarioComercial) {
        this.validade = validade;
        this.soEmHorarioComercial = soEmHorarioComercial;
    }

    public Duration getValidade() { return validade; }

    /** Andamento do pedido sai na hora; o resto respeita o horário da loja. */
    public boolean isSoEmHorarioComercial() { return soEmHorarioComercial; }
}
