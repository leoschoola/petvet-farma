package br.com.petvetfarma.api.validacao;

/**
 * Regras de CPF, telefone e CEP num lugar só. O banco guarda só os dígitos;
 * pontos, traços e parênteses são formatação de tela.
 */
public final class Documentos {

    private Documentos() {
    }

    public static String apenasDigitos(String valor) {
        return valor == null ? null : valor.replaceAll("\\D", "");
    }

    /**
     * Valida os dois dígitos verificadores do CPF.
     * Cada dígito é a soma ponderada dos anteriores (pesos 10..2 e depois 11..2), módulo 11.
     */
    public static boolean cpfValido(String cpf) {
        String d = apenasDigitos(cpf);
        if (d == null || d.length() != 11 || d.chars().distinct().count() == 1) {
            // 000.000.000-00, 111.111.111-11... passam na conta, mas não são CPFs reais.
            return false;
        }
        return digitoVerificador(d, 9) == d.charAt(9) - '0'
                && digitoVerificador(d, 10) == d.charAt(10) - '0';
    }

    private static int digitoVerificador(String digitos, int quantidade) {
        int soma = 0;
        for (int i = 0; i < quantidade; i++) {
            soma += (digitos.charAt(i) - '0') * (quantidade + 1 - i);
        }
        int resto = soma % 11;
        return resto < 2 ? 0 : 11 - resto;
    }

    /**
     * Código de barras GTIN (EAN-8, UPC-12, EAN-13, GTIN-14). O último dígito confere os outros:
     * da direita para a esquerda, pesos 3 e 1 alternados; o verificador completa a soma até a
     * próxima dezena. Pega erro de digitação e de leitura do leitor de código de barras.
     */
    public static boolean gtinValido(String codigo) {
        if (codigo == null || !codigo.matches("\\d{8}|\\d{12,14}")) {
            return false;
        }
        int soma = 0;
        int ultimo = codigo.length() - 1;
        for (int i = ultimo - 1, peso = 3; i >= 0; i--, peso = 4 - peso) {
            soma += (codigo.charAt(i) - '0') * peso;
        }
        int verificador = (10 - soma % 10) % 10;
        return verificador == codigo.charAt(ultimo) - '0';
    }
}
