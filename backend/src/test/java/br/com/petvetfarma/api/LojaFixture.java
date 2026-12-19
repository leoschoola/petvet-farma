package br.com.petvetfarma.api;

import br.com.petvetfarma.api.model.Loja;

import java.math.BigDecimal;

/** Dados de teste reaproveitados pelos testes unitários. */
public final class LojaFixture {

    private LojaFixture() {
    }

    public static Loja lojaPadrao() {
        return new Loja(1L, "PetVet Farma", "Rua José Barros Magaldi", "15", "Jardim São João", "São Paulo",
                "SP", "05815000", "1158510836", "551158510836", "petvetfarma",
                "Segunda a sábado, das 9h às 19h", new BigDecimal("-23.661000"), new BigDecimal("-46.772000"));
    }
}
