package br.com.petvetfarma.api.model;

import java.util.Set;

/**
 * Vacinas que a loja registra. Cada uma sabe para qual espécie serve e o intervalo padrão do reforço
 * (a veterinária pode informar outra data, como nas doses de filhote a cada 21 dias).
 */
public enum TipoVacina {
    V8("V8 (polivalente)", Set.of(Especie.CAO), 365),
    V10("V10 (polivalente)", Set.of(Especie.CAO), 365),
    ANTIRRABICA("Antirrábica", Set.of(Especie.CAO, Especie.GATO), 365),
    GRIPE_CANINA("Gripe canina", Set.of(Especie.CAO), 365),
    GIARDIA("Giárdia", Set.of(Especie.CAO), 365),
    V4("V4 (felina)", Set.of(Especie.GATO), 365),
    V5("V5 (felina)", Set.of(Especie.GATO), 365),
    FELV("FeLV (leucemia felina)", Set.of(Especie.GATO), 365);

    private final String nome;
    private final Set<Especie> especies;
    private final int intervaloDias;

    TipoVacina(String nome, Set<Especie> especies, int intervaloDias) {
        this.nome = nome;
        this.especies = especies;
        this.intervaloDias = intervaloDias;
    }

    public String getNome() { return nome; }
    public int getIntervaloDias() { return intervaloDias; }
    public boolean serve(Especie especie) { return especies.contains(especie); }
}
