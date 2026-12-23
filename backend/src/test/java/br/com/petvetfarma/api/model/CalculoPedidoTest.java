package br.com.petvetfarma.api.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculoPedidoTest {

    private static BigDecimal r(String v) {
        return new BigDecimal(v);
    }

    @Test
    void entregaSomaFreteEPagaTudoAgora() {
        CalculoPedido.Resultado c = CalculoPedido.calcular(List.of(r("20.00"), r("9.90")), TipoPedido.ENTREGA, r("0"), false);
        assertThat(c.subtotal()).isEqualByComparingTo("29.90");
        assertThat(c.frete()).isEqualByComparingTo("5.00");
        assertThat(c.total()).isEqualByComparingTo("34.90");
        assertThat(c.devidoAgora()).isEqualByComparingTo("34.90");
        assertThat(c.pagarOnline()).isEqualByComparingTo("34.90");
    }

    @Test
    void retiradaNaoTemFreteEPagaSoOSinalDeVintePorCento() {
        CalculoPedido.Resultado c = CalculoPedido.calcular(List.of(r("189.90")), TipoPedido.RETIRADA, r("0"), false);
        assertThat(c.frete()).isEqualByComparingTo("0");
        assertThat(c.devidoAgora()).isEqualByComparingTo("37.98");
    }

    @Test
    void sinalArredondaMeioCentavoParaCima() {
        // 20% de 12,35 = 2,47; de 0,03 = 0,006 → 0,01
        assertThat(CalculoPedido.sinal(r("12.35"))).isEqualByComparingTo("2.47");
        assertThat(CalculoPedido.sinal(r("0.03"))).isEqualByComparingTo("0.01");
    }

    @Test
    void creditoAbateOQueSeDeveAgoraSemPassarDele() {
        CalculoPedido.Resultado parcial = CalculoPedido.calcular(List.of(r("50.00")), TipoPedido.ENTREGA, r("20.00"), true);
        assertThat(parcial.creditoUsado()).isEqualByComparingTo("20.00");
        assertThat(parcial.pagarOnline()).isEqualByComparingTo("35.00");

        CalculoPedido.Resultado sobra = CalculoPedido.calcular(List.of(r("50.00")), TipoPedido.RETIRADA, r("80.00"), true);
        assertThat(sobra.creditoUsado()).isEqualByComparingTo("10.00"); // só o sinal
        assertThat(sobra.pagarOnline()).isEqualByComparingTo("0");
    }

    @Test
    void semMarcarUsarCreditoOSaldoFicaIntacto() {
        CalculoPedido.Resultado c = CalculoPedido.calcular(List.of(r("50.00")), TipoPedido.ENTREGA, r("20.00"), false);
        assertThat(c.creditoUsado()).isEqualByComparingTo("0");
        assertThat(c.pagarOnline()).isEqualByComparingTo("55.00");
    }
}
