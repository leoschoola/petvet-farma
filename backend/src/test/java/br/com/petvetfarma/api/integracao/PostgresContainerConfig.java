package br.com.petvetfarma.api.integracao;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Sobe um PostgreSQL 17 de verdade num container Docker para os testes de integração.
 *
 * <p>{@code @ServiceConnection} faz o Spring Boot ler host, porta, usuário e senha do container
 * e configurar o datasource sozinho: não há URL de banco escrita nos testes.</p>
 *
 * <p>Como o bean é criado uma vez por contexto e o Spring reaproveita o contexto entre as
 * classes de teste, o container sobe uma vez só para a suíte inteira.</p>
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainerConfig {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer("postgres:17-alpine");
    }
}
