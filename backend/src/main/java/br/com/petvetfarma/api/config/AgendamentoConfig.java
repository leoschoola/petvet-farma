package br.com.petvetfarma.api.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Liga os jobs @Scheduled. Nos testes fica desligado (app.jobs.ativos=false). */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.jobs.ativos", havingValue = "true")
public class AgendamentoConfig {
}
