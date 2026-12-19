package br.com.petvetfarma.api.exception;

/** O recurso pedido não existe (ex.: pet com id inexistente). Respondida como 404. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
