package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.exception.MuitasTentativasException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginTentativasServiceTest {

    /** Relógio que o teste avança na mão. */
    private static class RelogioManual extends Clock {
        private volatile Instant agora = Instant.parse("2026-12-20T12:00:00Z");

        void avancar(Duration d) { agora = agora.plus(d); }
        @Override public Instant instant() { return agora; }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }

    private final RelogioManual relogio = new RelogioManual();
    /** 3 tentativas por IP + email, 5 por email. */
    private final LoginTentativasService servico =
            new LoginTentativasService(3, 5, Duration.ofMinutes(15), Duration.ofMinutes(15), relogio);

    @Test
    void bloqueiaQuandoPassaDoLimiteDeTentativas() {
        for (int i = 0; i < 3; i++) {
            servico.registrarTentativa("ip", "a@a.com");
        }
        assertThatThrownBy(() -> servico.registrarTentativa("ip", "a@a.com"))
                .isInstanceOf(MuitasTentativasException.class);
    }

    @Test
    void desbloqueiaQuandoOTempoPassa() {
        for (int i = 0; i < 3; i++) servico.registrarTentativa("ip", "b@b.com");
        assertThatThrownBy(() -> servico.registrarTentativa("ip", "b@b.com"))
                .isInstanceOf(MuitasTentativasException.class);

        relogio.avancar(Duration.ofMinutes(16));

        assertThatCode(() -> servico.registrarTentativa("ip", "b@b.com")).doesNotThrowAnyException();
    }

    @Test
    void sucessoZeraOContador() {
        servico.registrarTentativa("ip", "c@c.com");
        servico.registrarTentativa("ip", "c@c.com");
        servico.registrarSucesso("ip", "c@c.com");
        servico.registrarTentativa("ip", "c@c.com");
        servico.registrarTentativa("ip", "c@c.com");

        assertThatCode(() -> servico.registrarTentativa("ip", "c@c.com")).doesNotThrowAnyException();
    }

    @Test
    void trocarDeIpNaoEscapaDoLimitePorEmail() {
        for (int i = 0; i < 5; i++) {
            servico.registrarTentativa("10.0.0." + i, "d@d.com");
        }
        assertThatThrownBy(() -> servico.registrarTentativa("10.0.0.99", "d@d.com"))
                .isInstanceOf(MuitasTentativasException.class);
    }

    @Test
    void bloqueioDoIpNaoAfetaOutroIpAbaixoDoLimitePorEmail() {
        for (int i = 0; i < 3; i++) servico.registrarTentativa("ip1", "e@e.com");

        assertThatCode(() -> servico.registrarTentativa("ip2", "e@e.com")).doesNotThrowAnyException();
    }

    @Test
    void tentativasAoMesmoTempoNaoPassamDoLimite() throws Exception {
        AtomicInteger liberadas = new AtomicInteger();
        try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
            List<Future<?>> tarefas = new ArrayList<>();
            for (int i = 0; i < 200; i++) {
                tarefas.add(pool.submit(() -> {
                    try {
                        servico.registrarTentativa("ip", "f@f.com");
                        liberadas.incrementAndGet();
                    } catch (MuitasTentativasException e) {
                        // esperado depois do limite
                    }
                }));
            }
            for (Future<?> t : tarefas) t.get();
        }
        assertThat(liberadas.get()).isEqualTo(3);
    }
}
