package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.exception.MuitasTentativasException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginTentativasServiceTest {

    /** Relógio que o teste avança na mão. */
    private static class RelogioManual extends Clock {
        private Instant agora = Instant.parse("2026-12-20T12:00:00Z");

        void avancar(Duration d) { agora = agora.plus(d); }
        @Override public Instant instant() { return agora; }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }

    private final RelogioManual relogio = new RelogioManual();
    private final LoginTentativasService servico =
            new LoginTentativasService(3, Duration.ofMinutes(15), Duration.ofMinutes(15), relogio);

    @Test
    void bloqueiaDepoisDoLimiteDeFalhas() {
        servico.registrarFalha("ip|a@a.com");
        servico.registrarFalha("ip|a@a.com");
        assertThatCode(() -> servico.verificar("ip|a@a.com")).doesNotThrowAnyException();

        servico.registrarFalha("ip|a@a.com");

        assertThatThrownBy(() -> servico.verificar("ip|a@a.com")).isInstanceOf(MuitasTentativasException.class);
    }

    @Test
    void desbloqueiaQuandoOTempoPassa() {
        for (int i = 0; i < 3; i++) servico.registrarFalha("ip|b@b.com");

        relogio.avancar(Duration.ofMinutes(16));

        assertThatCode(() -> servico.verificar("ip|b@b.com")).doesNotThrowAnyException();
    }

    @Test
    void sucessoZeraOContador() {
        servico.registrarFalha("ip|c@c.com");
        servico.registrarFalha("ip|c@c.com");
        servico.registrarSucesso("ip|c@c.com");
        servico.registrarFalha("ip|c@c.com");

        assertThatCode(() -> servico.verificar("ip|c@c.com")).doesNotThrowAnyException();
    }

    @Test
    void bloqueioDeUmaChaveNaoAfetaOutra() {
        for (int i = 0; i < 3; i++) servico.registrarFalha("ip1|d@d.com");

        assertThatCode(() -> servico.verificar("ip2|d@d.com")).doesNotThrowAnyException();
    }
}
