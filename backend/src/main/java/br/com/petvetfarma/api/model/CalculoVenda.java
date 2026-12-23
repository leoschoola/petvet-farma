package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * As contas da venda, sem banco e sem Spring: recebe números, devolve números. Por ser uma
 * classe pura, dá para testar todas as bordas (desconto, troco, taxa, arredondamento) com
 * testes de unidade rápidos, sem subir a aplicação.
 */
public final class CalculoVenda {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private CalculoVenda() {
    }

    /** Valores finais de uma venda. {@code valorRecebido} e {@code troco} só no dinheiro. */
    public record Resultado(BigDecimal subtotal, BigDecimal desconto, BigDecimal total,
                            BigDecimal valorRecebido, BigDecimal troco, BigDecimal taxa) {
    }

    /**
     * @param totaisDosItens total de cada item, já arredondado (preço × quantidade)
     * @param taxaPercentual taxa da maquininha (0 para dinheiro e Pix)
     */
    public static Resultado calcular(List<BigDecimal> totaisDosItens, TipoDesconto tipoDesconto,
                                     BigDecimal valorDesconto, FormaPagamento forma, BigDecimal valorRecebido,
                                     BigDecimal taxaPercentual) {
        if (totaisDosItens.isEmpty()) {
            throw new RegraNegocioException("a venda precisa de pelo menos um item");
        }
        BigDecimal subtotal = Moeda.arredondar(totaisDosItens.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal desconto = desconto(subtotal, tipoDesconto, valorDesconto);
        if (desconto.compareTo(subtotal) >= 0) {
            throw new RegraNegocioException("o desconto não pode ser igual ou maior que o subtotal");
        }
        BigDecimal total = subtotal.subtract(desconto);

        BigDecimal recebido = null;
        BigDecimal troco = null;
        if (forma == FormaPagamento.DINHEIRO) {
            if (valorRecebido == null) {
                throw new RegraNegocioException("informe o valor recebido em dinheiro");
            }
            recebido = Moeda.arredondar(valorRecebido);
            if (recebido.compareTo(total) < 0) {
                throw new RegraNegocioException("valor recebido menor que o total de " + Moeda.formatar(total));
            }
            troco = recebido.subtract(total);
        } else if (valorRecebido != null) {
            throw new RegraNegocioException("valor recebido é só para pagamento em dinheiro");
        }

        BigDecimal taxa = Moeda.arredondar(total.multiply(taxaPercentual).divide(CEM));
        return new Resultado(subtotal, desconto, total, recebido, troco, taxa);
    }

    /** Desconto em reais: o valor digitado. Em %: a porcentagem do subtotal, arredondada. */
    public static BigDecimal desconto(BigDecimal subtotal, TipoDesconto tipo, BigDecimal valor) {
        if (tipo == null || valor == null || valor.signum() == 0) {
            return Moeda.arredondar(BigDecimal.ZERO);
        }
        if (valor.signum() < 0) {
            throw new RegraNegocioException("o desconto não pode ser negativo");
        }
        if (tipo == TipoDesconto.VALOR) {
            return Moeda.arredondar(valor);
        }
        if (valor.compareTo(CEM) > 0) {
            throw new RegraNegocioException("desconto em porcentagem vai de 0 a 100");
        }
        return Moeda.arredondar(subtotal.multiply(valor).divide(CEM));
    }

    /**
     * O desconto passa do limite? Compara em dinheiro, já arredondado: o teto é "limite% do subtotal" em
     * centavos. Assim 10% de R$ 12,35 (R$ 1,235 → R$ 1,24) fica dentro do limite de 10%, como a pessoa espera.
     */
    public static boolean passaDoLimite(BigDecimal subtotal, BigDecimal desconto, BigDecimal limitePercentual) {
        BigDecimal teto = Moeda.arredondar(subtotal.multiply(limitePercentual).divide(CEM));
        return desconto.compareTo(teto) > 0;
    }
}
