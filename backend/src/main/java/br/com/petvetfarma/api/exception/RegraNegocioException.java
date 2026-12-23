package br.com.petvetfarma.api.exception;

/**
 * O dado chegou no formato certo, mas viola uma regra do negócio
 * (ex.: reservar mais unidades do que há em estoque). Respondida como 422 Unprocessable Content.
 */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
