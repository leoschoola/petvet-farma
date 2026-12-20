package br.com.petvetfarma.api.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProdutoTest {

    private Produto produto(TipoVenda tipo, String preco) {
        return new Produto("Teste", null, null, null, null, tipo, new BigDecimal(preco), false, false, 0);
    }

    @Test
    void granelCobraPeloPesoEArredondaParaCentavos() {
        Produto granel = produto(TipoVenda.GRANEL, "24.90");

        // 24,90 × 0,350 = 8,715 → 8,72 (HALF_UP, como no caixa)
        assertThat(granel.precoPara(350)).isEqualByComparingTo("8.72");
        assertThat(granel.precoPara(1000)).isEqualByComparingTo("24.90");
        assertThat(granel.precoPara(1)).isEqualByComparingTo("0.02");
    }

    @Test
    void unidadeMultiplicaSemErroDePontoFlutuante() {
        Produto bifinho = produto(TipoVenda.UNIDADE, "0.10");

        // Com double, 0.1 × 3 = 0.30000000000000004. Com BigDecimal, 0.30 exato.
        assertThat(bifinho.precoPara(3)).isEqualByComparingTo("0.30");
        assertThat(bifinho.precoPara(3).scale()).isEqualTo(2);
    }
}
