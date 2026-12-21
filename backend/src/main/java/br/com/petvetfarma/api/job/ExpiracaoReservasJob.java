package br.com.petvetfarma.api.job;

import br.com.petvetfarma.api.service.PedidoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Todo dia, 00:05 em São Paulo: reservas que passaram do dia da retirada expiram, o estoque volta e
 * o sinal vira crédito. Cada reserva numa transação própria (o service é outro bean, então o
 * {@code @Transactional} de {@code expirar} vale): uma falha não desfaz as outras.
 */
@Component
@ConditionalOnProperty(name = "app.jobs.ativos", havingValue = "true")
public class ExpiracaoReservasJob {

    private static final Logger log = LoggerFactory.getLogger(ExpiracaoReservasJob.class);

    private final PedidoService pedidoService;

    public ExpiracaoReservasJob(PedidoService pedidoService) {
        this.pedidoService = pedidoService;
    }

    @Scheduled(cron = "0 5 0 * * *", zone = "America/Sao_Paulo")
    public void executar() {
        int expiradas = 0;
        for (Long id : pedidoService.reservasVencidas()) {
            try {
                if (pedidoService.expirar(id)) {
                    expiradas++;
                }
            } catch (RuntimeException e) {
                log.error("falha ao expirar a reserva {}", id, e);
            }
        }
        log.info("job de reservas: {} expiradas", expiradas);
    }
}
