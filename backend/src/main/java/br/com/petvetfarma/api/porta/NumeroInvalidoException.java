package br.com.petvetfarma.api.porta;

/** O telefone não recebe WhatsApp. Diferente de uma queda de rede, tentar de novo não resolve. */
public class NumeroInvalidoException extends RuntimeException {
    public NumeroInvalidoException() {
        super("o número não recebe WhatsApp");
    }
}
