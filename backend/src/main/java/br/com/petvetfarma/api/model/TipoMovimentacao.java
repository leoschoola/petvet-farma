package br.com.petvetfarma.api.model;

/**
 * Tipos de linha do livro-razão de estoque. VENDA entrou na fase 3 (V4) e sempre aponta para a venda;
 * PEDIDO e DEVOLUCAO_PEDIDO entraram na fase 4 (V5) e sempre apontam para o pedido da loja online.
 */
public enum TipoMovimentacao {
    ENTRADA(true),
    AJUSTE_POSITIVO(true),
    AJUSTE_NEGATIVO(false),
    PERDA(false),
    VENDA(false),
    PEDIDO(false),
    DEVOLUCAO_PEDIDO(true);

    private final boolean entrada;

    TipoMovimentacao(boolean entrada) {
        this.entrada = entrada;
    }

    public boolean isEntrada() {
        return entrada;
    }
}
