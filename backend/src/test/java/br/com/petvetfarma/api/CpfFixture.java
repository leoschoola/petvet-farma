package br.com.petvetfarma.api;

import java.util.concurrent.atomic.AtomicLong;

/** Gera CPFs válidos e diferentes para cada teste (o banco não aceita CPF repetido). */
public final class CpfFixture {

    private static final AtomicLong SEQUENCIA = new AtomicLong(100_000_000L + (System.nanoTime() % 800_000_000L));

    private CpfFixture() {
    }

    public static String novo() {
        String base = String.format("%09d", SEQUENCIA.incrementAndGet() % 1_000_000_000L);
        int d1 = digito(base, 10);
        int d2 = digito(base + d1, 11);
        return base + d1 + d2;
    }

    private static int digito(String digitos, int pesoInicial) {
        int soma = 0;
        for (int i = 0; i < digitos.length(); i++) {
            soma += (digitos.charAt(i) - '0') * (pesoInicial - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }
}
