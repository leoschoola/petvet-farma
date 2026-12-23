package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.PainelDTO;
import br.com.petvetfarma.api.model.TipoVenda;
import br.com.petvetfarma.api.repository.PainelRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PainelServiceTest {

    @Test
    void diaSemVendaApareceZerado() {
        LocalDate de = LocalDate.of(2026, 12, 20);
        List<PainelDTO.Dia> dias = PainelService.todosOsDias(de, de.plusDays(2),
                List.of(new PainelDTO.Dia(de.plusDays(1), new BigDecimal("50.00"))));

        assertThat(dias).extracting(PainelDTO.Dia::total)
                .containsExactly(BigDecimal.ZERO, new BigDecimal("50.00"), BigDecimal.ZERO);
    }

    @Test
    void produtoSemCustoFicaForaDaMargemEmVezDeVirarLucro() {
        PainelDTO.MargemProdutos margem = PainelService.margem(List.of(
                new PainelRepository.Produto(1L, "Ração", TipoVenda.UNIDADE, 2, new BigDecimal("200.00"), new BigDecimal("140.00")),
                new PainelRepository.Produto(2L, "Coleira", TipoVenda.UNIDADE, 1, new BigDecimal("30.00"), null)));

        assertThat(margem.vendido()).isEqualByComparingTo("200.00");
        assertThat(margem.margem()).isEqualByComparingTo("60.00");
        assertThat(margem.semCusto()).isEqualTo(1);
    }
}
