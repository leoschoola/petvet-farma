package br.com.petvetfarma.api.model;

/** Como o cliente pagou. Débito e crédito passam pela maquininha e pagam taxa. */
public enum FormaPagamento {
    DINHEIRO,
    PIX,
    DEBITO,
    CREDITO;

    public boolean isCartao() {
        return this == DEBITO || this == CREDITO;
    }
}
