package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.exception.RegraNegocioException;

/** A operadora recusou: vira 422 como qualquer regra de negócio, e a transação desfaz tudo. */
public class PagamentoRecusadoException extends RegraNegocioException {
    public PagamentoRecusadoException(String mensagem) {
        super(mensagem);
    }
}
