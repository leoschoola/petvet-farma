package br.com.petvetfarma.api.exception;

/** A operação conflita com o estado atual (ex.: CPF já cadastrado). Respondida como 409. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
