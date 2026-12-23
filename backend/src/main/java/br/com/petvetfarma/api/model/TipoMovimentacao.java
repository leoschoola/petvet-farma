package br.com.petvetfarma.api.model;

/** Tipos de linha do livro-razão de estoque. VENDA entrou na fase 3 (V4) e sempre aponta para a venda. */
public enum TipoMovimentacao {
    ENTRADA(true),
    AJUSTE_POSITIVO(true),
    AJUSTE_NEGATIVO(false),
    PERDA(false),
    VENDA(false);

    private final boolean entrada;

    TipoMovimentacao(boolean entrada) {
        this.entrada = entrada;
    }

    public boolean isEntrada() {
        return entrada;
    }
}
