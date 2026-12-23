package br.com.petvetfarma.api.job;

import br.com.petvetfarma.api.service.EnvioMensagensService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Esvazia a fila de WhatsApp a cada 30 segundos. {@code fixedDelay} conta a partir do FIM da rodada anterior:
 * uma rodada lenta nunca se sobrepõe à próxima.
 */
@Component
@ConditionalOnProperty(name = "app.jobs.ativos", havingValue = "true")
public class EnvioMensagensJob {

    private final EnvioMensagensService envioMensagensService;

    public EnvioMensagensJob(EnvioMensagensService envioMensagensService) {
        this.envioMensagensService = envioMensagensService;
    }

    @Scheduled(fixedDelay = 30_000, initialDelay = 10_000)
    public void executar() {
        envioMensagensService.enviarPendentes();
    }
}
