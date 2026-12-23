package br.com.petvetfarma.api.exception;

/**
 * Regra de posse: a pessoa está autenticada e tem o perfil certo, mas o recurso não é dela
 * (ex.: cliente tentando ver o pet de outro cliente). Respondida como 403.
 */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
