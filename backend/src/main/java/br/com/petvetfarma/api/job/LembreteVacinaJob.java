package br.com.petvetfarma.api.job;

import br.com.petvetfarma.api.service.RetencaoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Segunda a sábado, 10h: põe na fila o lembrete das vacinas que vencem em até 7 dias. */
@Component
@ConditionalOnProperty(name = "app.jobs.ativos", havingValue = "true")
public class LembreteVacinaJob {

    private static final Logger log = LoggerFactory.getLogger(LembreteVacinaJob.class);

    private final RetencaoService retencaoService;

    public LembreteVacinaJob(RetencaoService retencaoService) {
        this.retencaoService = retencaoService;
    }

    @Scheduled(cron = "0 0 10 * * MON-SAT", zone = "America/Sao_Paulo")
    public void executar() {
        log.info("job de vacinas: {} lembretes na fila", retencaoService.enfileirarLembretesDeVacina());
    }
}
