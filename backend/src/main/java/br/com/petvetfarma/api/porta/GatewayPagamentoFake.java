package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.model.MetodoPagamentoOnline;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.UUID;

/** Gateway de mentira: aprova tudo, a não ser que peçam para simular a recusa. Nenhum dado de cartão passa por aqui. */
@Component
public class GatewayPagamentoFake implements GatewayPagamento {

    private static final Logger log = LoggerFactory.getLogger(GatewayPagamentoFake.class);

    @Override
    public Cobranca cobrar(BigDecimal valor, MetodoPagamentoOnline metodo, boolean simularRecusa, String descricao) {
        if (simularRecusa) {
            throw new PagamentoRecusadoException("pagamento recusado pela operadora (simulação)");
        }
        String id = "FAKE-" + UUID.randomUUID();
        log.info("cobrança simulada {} via {}", id, metodo);
        return new Cobranca(id);
    }

    @Override
    public void estornar(String cobrancaId, BigDecimal valor) {
        log.info("estorno simulado da cobrança {}", cobrancaId);
    }
}
