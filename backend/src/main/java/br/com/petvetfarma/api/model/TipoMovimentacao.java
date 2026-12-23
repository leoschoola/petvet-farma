package br.com.petvetfarma.api.model;

/** Tipos de linha do livro-razão de estoque. A venda (fase 3) entra por nova migração. */
public enum TipoMovimentacao {
    ENTRADA(true),
    AJUSTE_POSITIVO(true),
    AJUSTE_NEGATIVO(false),
    PERDA(false);

    private final boolean entrada;

    TipoMovimentacao(boolean entrada) {
        this.entrada = entrada;
    }

    public boolean isEntrada() {
        return entrada;
    }
}
