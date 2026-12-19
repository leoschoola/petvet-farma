package br.com.petvetfarma.api.integracao;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base dos testes de integração: aplicação inteira (controllers, services, segurança, Flyway)
 * contra um PostgreSQL real. O MockMvc faz requisições HTTP sem abrir porta de rede.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresContainerConfig.class)
public abstract class IntegracaoBase {
}
