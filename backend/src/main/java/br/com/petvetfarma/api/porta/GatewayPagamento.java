package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.model.MetodoPagamentoOnline;

import java.math.BigDecimal;

/**
 * Porta para o mundo externo: cobrar e estornar. As regras (PedidoService) só conhecem esta
 * interface. Hoje a implementação é fake; trocar por Mercado Pago ou Stripe vira uma classe nova,
 * sem mexer no service. É a "arquitetura hexagonal" em pequeno.
 */
public interface GatewayPagamento {

    /**
     * @param simularRecusa só a implementação fake olha: serve para a demo e os testes mostrarem o caminho
     *                      do pagamento recusado. Um gateway de verdade decide sozinho.
     * @throws PagamentoRecusadoException quando a operadora recusa
     */
    Cobranca cobrar(BigDecimal valor, MetodoPagamentoOnline metodo, boolean simularRecusa, String descricao);

    void estornar(String cobrancaId, BigDecimal valor);

    record Cobranca(String id) {
    }
}
