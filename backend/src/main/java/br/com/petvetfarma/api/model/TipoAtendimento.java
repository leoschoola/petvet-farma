package br.com.petvetfarma.api.model;

/** Cirurgia e eutanásia só podem ser assinadas com um termo de consentimento assinado pelo tutor. */
public enum TipoAtendimento {
    CONSULTA(null), RETORNO(null), VACINACAO(null), CIRURGIA(TipoTermo.CIRURGIA), EUTANASIA(TipoTermo.EUTANASIA);

    private final TipoTermo termoExigido;

    TipoAtendimento(TipoTermo termoExigido) {
        this.termoExigido = termoExigido;
    }

    /** O termo que precisa estar assinado para este atendimento ser assinado, ou null se não precisa. */
    public TipoTermo termoExigido() {
        return termoExigido;
    }
}
