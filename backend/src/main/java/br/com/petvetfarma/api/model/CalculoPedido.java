package br.com.petvetfarma.api.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * As contas do pedido online, sem banco e sem Spring (como o CalculoVenda): frete, sinal de 20%,
 * quanto o crédito cobre e quanto sobra para pagar pela internet.
 */
public final class CalculoPedido {

    public static final BigDecimal FRETE = new BigDecimal("5.00");
    public static final BigDecimal PERCENTUAL_SINAL = new BigDecimal("20");
    private static final BigDecimal CEM = new BigDecimal("100");

    private CalculoPedido() {
    }

    /**
     * @param devidoAgora  o total (entrega) ou o sinal (retirada): o que precisa ser pago agora
     * @param creditoUsado quanto do saldo de crédito abate o devido agora
     * @param pagarOnline  o resto, cobrado pelo gateway (pode ser zero se o crédito cobriu tudo)
     */
    public record Resultado(BigDecimal subtotal, BigDecimal frete, BigDecimal total, BigDecimal devidoAgora,
                            BigDecimal creditoUsado, BigDecimal pagarOnline) {
    }

    public static Resultado calcular(List<BigDecimal> totaisDosItens, TipoPedido tipo, BigDecimal saldoCredito,
                                     boolean usarCredito) {
        BigDecimal subtotal = Moeda.arredondar(totaisDosItens.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal frete = tipo == TipoPedido.ENTREGA ? FRETE : Moeda.arredondar(BigDecimal.ZERO);
        BigDecimal total = subtotal.add(frete);
        BigDecimal devidoAgora = tipo == TipoPedido.ENTREGA ? total : sinal(total);
        BigDecimal credito = usarCredito && saldoCredito.signum() > 0 ? saldoCredito.min(devidoAgora)
                : Moeda.arredondar(BigDecimal.ZERO);
        return new Resultado(subtotal, frete, total, devidoAgora, Moeda.arredondar(credito),
                Moeda.arredondar(devidoAgora.subtract(credito)));
    }

    /** 20% do total, arredondando meio centavo para cima. */
    public static BigDecimal sinal(BigDecimal total) {
        return Moeda.arredondar(total.multiply(PERCENTUAL_SINAL).divide(CEM));
    }
}
