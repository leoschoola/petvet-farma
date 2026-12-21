package br.com.petvetfarma.api.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.Locale;

/** Dinheiro sempre com 2 casas e arredondamento HALF_UP (meio centavo sobe), como na escola. */
public final class Moeda {

    private static final Locale BRASIL = Locale.of("pt", "BR");

    private Moeda() {
    }

    public static BigDecimal arredondar(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    /** "R$ 1.234,56", com espaço comum (o Java usa um espaço especial que atrapalha mensagens e testes). */
    public static String formatar(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(BRASIL).format(valor).replace('\u00a0', ' ');
    }
}
