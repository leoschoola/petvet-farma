package br.com.petvetfarma.api.job;

import br.com.petvetfarma.api.service.RetencaoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Segunda a sábado, 10h30: convida quem completou 30, 60 ou 90 dias sem aparecer. */
@Component
@ConditionalOnProperty(name = "app.jobs.ativos", havingValue = "true")
public class ClientesSumidosJob {

    private static final Logger log = LoggerFactory.getLogger(ClientesSumidosJob.class);

    private final RetencaoService retencaoService;

    public ClientesSumidosJob(RetencaoService retencaoService) {
        this.retencaoService = retencaoService;
    }

    @Scheduled(cron = "0 30 10 * * MON-SAT", zone = "America/Sao_Paulo")
    public void executar() {
        log.info("job de clientes sumidos: {} convites na fila", retencaoService.enfileirarConvites());
    }
}
