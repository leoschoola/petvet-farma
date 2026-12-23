package br.com.petvetfarma.api.dto;

import br.com.petvetfarma.api.model.TipoVenda;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Tudo o que o dono vê ao abrir o sistema: o período escolhido e o que pede atenção agora. */
public record PainelDTO(
        LocalDate de, LocalDate ate,
        long vendas, BigDecimal faturamento, BigDecimal ticketMedio, BigDecimal taxas, BigDecimal liquido,
        /** Faturamento do período imediatamente anterior, do mesmo tamanho. */
        BigDecimal faturamentoAnterior,
        List<Dia> porDia, List<Origem> porOrigem, List<ProdutoVendido> produtos,
        MargemProdutos margemProdutos, MargemExamesDTO exames, Agora agora
) {

    public record Dia(LocalDate dia, BigDecimal total) {
    }

    /** BALCAO, ENTREGA ou RETIRADA. */
    public record Origem(String origem, long quantidade, BigDecimal total) {
    }

    /** {@code custo} e {@code margem} nulos quando nenhuma entrada do produto informou o custo. */
    public record ProdutoVendido(Long produtoId, String nome, TipoVenda tipoVenda, long quantidade, BigDecimal total,
                                 BigDecimal custo, BigDecimal margem) {
    }

    /** Estimativa pelo custo médio das entradas. {@code semCusto} = produtos vendidos que ficaram de fora. */
    public record MargemProdutos(BigDecimal vendido, BigDecimal custo, BigDecimal margem, long semCusto) {
    }

    public record Agora(boolean caixaAberto, BigDecimal dinheiroEsperado, long entregasEmAndamento, long retiradasHoje,
                        List<EstoqueItemDTO> reposicao, long vacinasVencendo, long clientesSumidos, long mensagensComFalha) {
    }
}
