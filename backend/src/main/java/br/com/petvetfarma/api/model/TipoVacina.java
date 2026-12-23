package br.com.petvetfarma.api.model;

import java.util.Set;

/**
 * Vacinas que a loja registra. Cada uma sabe para qual espécie serve e o intervalo padrão do reforço
 * (a veterinária pode informar outra data, como nas doses de filhote a cada 21 dias).
 */
public enum TipoVacina {
    V8("V8 (polivalente)", "POLIVALENTE_CANINA", Set.of(Especie.CAO), 365),
    V10("V10 (polivalente)", "POLIVALENTE_CANINA", Set.of(Especie.CAO), 365),
    ANTIRRABICA("Antirrábica", "ANTIRRABICA", Set.of(Especie.CAO, Especie.GATO), 365),
    GRIPE_CANINA("Gripe canina", "GRIPE_CANINA", Set.of(Especie.CAO), 365),
    GIARDIA("Giárdia", "GIARDIA", Set.of(Especie.CAO), 365),
    V4("V4 (felina)", "POLIVALENTE_FELINA", Set.of(Especie.GATO), 365),
    V5("V5 (felina)", "POLIVALENTE_FELINA", Set.of(Especie.GATO), 365),
    FELV("FeLV (leucemia felina)", "FELV", Set.of(Especie.GATO), 365);

    private final String nome;
    /** Vacinas do mesmo grupo se substituem: tomar a V10 renova o lembrete da V8. */
    private final String grupo;
    private final Set<Especie> especies;
    private final int intervaloDias;

    TipoVacina(String nome, String grupo, Set<Especie> especies, int intervaloDias) {
        this.nome = nome;
        this.grupo = grupo;
        this.especies = especies;
        this.intervaloDias = intervaloDias;
    }

    public String getNome() { return nome; }
    public String getGrupo() { return grupo; }
    public int getIntervaloDias() { return intervaloDias; }
    public boolean serve(Especie especie) { return especies.contains(especie); }
}
