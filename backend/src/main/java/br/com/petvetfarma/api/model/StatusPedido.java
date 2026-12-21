package br.com.petvetfarma.api.model;

import java.util.Map;
import java.util.Set;

/**
 * Máquina de estados do pedido. Cada status sabe para onde pode ir; o service recusa (422) qualquer
 * outro salto, como pular de RECEBIDO direto para ENTREGUE.
 *
 * <pre>
 * Entrega:  RECEBIDO → SEPARANDO → SAIU_PARA_ENTREGA → ENTREGUE      (RECEBIDO → CANCELADO)
 * Retirada: RESERVADO → RETIRADO | EXPIRADO | CANCELADO
 * </pre>
 */
public enum StatusPedido {
    RECEBIDO("pedido recebido"),
    SEPARANDO("separando os produtos"),
    SAIU_PARA_ENTREGA("saiu para entrega"),
    ENTREGUE("entregue"),
    RESERVADO("reservado para retirada"),
    RETIRADO("retirado na loja"),
    EXPIRADO("reserva expirada"),
    CANCELADO("cancelado");

    private static final Map<StatusPedido, Set<StatusPedido>> PROXIMOS = Map.of(
            RECEBIDO, Set.of(SEPARANDO, CANCELADO),
            SEPARANDO, Set.of(SAIU_PARA_ENTREGA),
            SAIU_PARA_ENTREGA, Set.of(ENTREGUE),
            RESERVADO, Set.of(RETIRADO, EXPIRADO, CANCELADO));

    private final String descricao;

    StatusPedido(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    public boolean podeIrPara(StatusPedido novo) {
        return PROXIMOS.getOrDefault(this, Set.of()).contains(novo);
    }

    /** O próximo passo da entrega (o botão "avançar" da equipe), ou null se não há. */
    public StatusPedido proximoDaEntrega() {
        return switch (this) {
            case RECEBIDO -> SEPARANDO;
            case SEPARANDO -> SAIU_PARA_ENTREGA;
            case SAIU_PARA_ENTREGA -> ENTREGUE;
            default -> null;
        };
    }

    public boolean isFinal() {
        return PROXIMOS.getOrDefault(this, Set.of()).isEmpty();
    }

    public static StatusPedido inicial(TipoPedido tipo) {
        return tipo == TipoPedido.ENTREGA ? RECEBIDO : RESERVADO;
    }
}
