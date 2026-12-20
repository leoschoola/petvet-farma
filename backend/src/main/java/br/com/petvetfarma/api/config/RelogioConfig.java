package br.com.petvetfarma.api.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * O "agora" vira uma dependência injetável. Em produção é o relógio de São Paulo;
 * no teste, um relógio fixo, e regras com data (idade do pet, validade, reserva vencida)
 * ficam testáveis sem depender do dia em que o teste roda.
 */
@Configuration
public class RelogioConfig {

    @Bean
    public Clock relogio() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }
}
