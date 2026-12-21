package br.com.petvetfarma.api.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StatusPedidoTest {

    @Test
    void entregaSegueOsPassosSemPular() {
        assertThat(StatusPedido.RECEBIDO.podeIrPara(StatusPedido.SEPARANDO)).isTrue();
        assertThat(StatusPedido.RECEBIDO.podeIrPara(StatusPedido.ENTREGUE)).isFalse();
        assertThat(StatusPedido.SEPARANDO.podeIrPara(StatusPedido.CANCELADO)).isFalse();
        assertThat(StatusPedido.SAIU_PARA_ENTREGA.proximoDaEntrega()).isEqualTo(StatusPedido.ENTREGUE);
        assertThat(StatusPedido.ENTREGUE.proximoDaEntrega()).isNull();
    }

    @Test
    void reservaTerminaEmRetiradaExpiradaOuCancelada() {
        assertThat(StatusPedido.RESERVADO.podeIrPara(StatusPedido.RETIRADO)).isTrue();
        assertThat(StatusPedido.RESERVADO.podeIrPara(StatusPedido.EXPIRADO)).isTrue();
        assertThat(StatusPedido.RESERVADO.podeIrPara(StatusPedido.SEPARANDO)).isFalse();
        assertThat(StatusPedido.RESERVADO.proximoDaEntrega()).isNull();
        assertThat(StatusPedido.EXPIRADO.isFinal()).isTrue();
        assertThat(StatusPedido.CANCELADO.podeIrPara(StatusPedido.RESERVADO)).isFalse();
    }

    @Test
    void statusInicialDependeDoTipo() {
        assertThat(StatusPedido.inicial(TipoPedido.ENTREGA)).isEqualTo(StatusPedido.RECEBIDO);
        assertThat(StatusPedido.inicial(TipoPedido.RETIRADA)).isEqualTo(StatusPedido.RESERVADO);
    }
}
