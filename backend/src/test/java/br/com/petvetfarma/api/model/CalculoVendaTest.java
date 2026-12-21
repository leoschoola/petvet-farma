package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CalculoVendaTest {

    private static final BigDecimal SEM_TAXA = BigDecimal.ZERO;

    private static BigDecimal r(String valor) {
        return new BigDecimal(valor);
    }

    @Test
    void somaItensSemDescontoNoPix() {
        CalculoVenda.Resultado res = CalculoVenda.calcular(List.of(r("89.90"), r("8.72")), null, null,
                FormaPagamento.PIX, null, SEM_TAXA);
        assertThat(res.subtotal()).isEqualByComparingTo("98.62");
        assertThat(res.desconto()).isEqualByComparingTo("0");
        assertThat(res.total()).isEqualByComparingTo("98.62");
        assertThat(res.troco()).isNull();
        assertThat(res.taxa()).isEqualByComparingTo("0");
    }

    @Test
    void descontoEmPorcentagemArredondaMeioCentavoParaCima() {
        // 5% de 24,90 = 1,245 → 1,25 (HALF_UP)
        CalculoVenda.Resultado res = CalculoVenda.calcular(List.of(r("24.90")), TipoDesconto.PERCENTUAL, r("5"),
                FormaPagamento.PIX, null, SEM_TAXA);
        assertThat(res.desconto()).isEqualByComparingTo("1.25");
        assertThat(res.total()).isEqualByComparingTo("23.65");
    }

    @Test
    void descontoEmReais() {
        CalculoVenda.Resultado res = CalculoVenda.calcular(List.of(r("50.00")), TipoDesconto.VALOR, r("5.50"),
                FormaPagamento.PIX, null, SEM_TAXA);
        assertThat(res.total()).isEqualByComparingTo("44.50");
    }

    @Test
    void descontoNaoPodeZerarNemPassarDoSubtotal() {
        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(r("10.00")), TipoDesconto.VALOR, r("10.00"),
                FormaPagamento.PIX, null, SEM_TAXA))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("o desconto não pode ser igual ou maior que o subtotal");
        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(r("10.00")), TipoDesconto.PERCENTUAL, r("101"),
                FormaPagamento.PIX, null, SEM_TAXA))
                .hasMessage("desconto em porcentagem vai de 0 a 100");
        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(r("10.00")), TipoDesconto.VALOR, r("-1"),
                FormaPagamento.PIX, null, SEM_TAXA))
                .hasMessage("o desconto não pode ser negativo");
    }

    @Test
    void dinheiroCalculaTrocoEExigeValorSuficiente() {
        CalculoVenda.Resultado res = CalculoVenda.calcular(List.of(r("37.40")), null, null,
                FormaPagamento.DINHEIRO, r("50"), SEM_TAXA);
        assertThat(res.valorRecebido()).isEqualByComparingTo("50.00");
        assertThat(res.troco()).isEqualByComparingTo("12.60");

        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(r("37.40")), null, null,
                FormaPagamento.DINHEIRO, r("30"), SEM_TAXA))
                .hasMessage("valor recebido menor que o total de R$ 37,40");
        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(r("37.40")), null, null,
                FormaPagamento.DINHEIRO, null, SEM_TAXA))
                .hasMessage("informe o valor recebido em dinheiro");
    }

    @Test
    void valorRecebidoSoNoDinheiro() {
        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(r("10.00")), null, null,
                FormaPagamento.DEBITO, r("10"), r("1.99")))
                .hasMessage("valor recebido é só para pagamento em dinheiro");
    }

    @Test
    void taxaDoCartaoSobreOTotalComDesconto() {
        // total 90,00 × 3,49% = 3,141 → 3,14
        CalculoVenda.Resultado res = CalculoVenda.calcular(List.of(r("100.00")), TipoDesconto.PERCENTUAL, r("10"),
                FormaPagamento.CREDITO, null, r("3.49"));
        assertThat(res.total()).isEqualByComparingTo("90.00");
        assertThat(res.taxa()).isEqualByComparingTo("3.14");
    }

    @Test
    void limiteDoFuncionarioComparaEmCentavos() {
        assertThat(CalculoVenda.passaDoLimite(r("50.00"), r("5.00"), BigDecimal.TEN)).isFalse();
        assertThat(CalculoVenda.passaDoLimite(r("50.00"), r("5.01"), BigDecimal.TEN)).isTrue();
        // 10% de 12,35 = 1,235 → 1,24: quem digitou 10% não pode ser barrado pelo arredondamento.
        BigDecimal desconto = CalculoVenda.calcular(List.of(r("12.35")), TipoDesconto.PERCENTUAL, BigDecimal.TEN,
                FormaPagamento.PIX, null, BigDecimal.ZERO).desconto();
        assertThat(CalculoVenda.passaDoLimite(r("12.35"), desconto, BigDecimal.TEN)).isFalse();
    }

    @Test
    void vendaSemItensERecusada() {
        assertThatThrownBy(() -> CalculoVenda.calcular(List.of(), null, null, FormaPagamento.PIX, null, SEM_TAXA))
                .hasMessage("a venda precisa de pelo menos um item");
    }
}
