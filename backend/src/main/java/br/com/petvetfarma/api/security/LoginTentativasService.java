package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.exception.MuitasTentativasException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Proteção contra força bruta: depois de N senhas erradas para o mesmo email vindo do
 * mesmo IP, o login fica bloqueado (429) por um tempo.
 *
 * <p>A chave é IP + email: um atacante não consegue bloquear a conta de outra pessoa para
 * todo mundo, só para o próprio IP. Os contadores ficam em memória
 * ({@link ConcurrentHashMap}, seguro para várias requisições ao mesmo tempo). Com várias
 * instâncias da API, o lugar certo seria um Redis.</p>
 */
@Service
public class LoginTentativasService {

    private record Registro(int falhas, Instant inicioJanela, Instant bloqueadoAte) {
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();
    private final int maxTentativas;
    private final Duration janela;
    private final Duration bloqueio;
    private final Clock relogio;

    @Autowired
    public LoginTentativasService(@Value("${app.login.max-tentativas:5}") int maxTentativas,
                                  @Value("${app.login.janela-minutos:15}") long janelaMinutos,
                                  @Value("${app.login.bloqueio-minutos:15}") long bloqueioMinutos) {
        this(maxTentativas, Duration.ofMinutes(janelaMinutos), Duration.ofMinutes(bloqueioMinutos), Clock.systemUTC());
    }

    /** Para testes: o relógio controlável permite "avançar o tempo" sem esperar 15 minutos. */
    LoginTentativasService(int maxTentativas, Duration janela, Duration bloqueio, Clock relogio) {
        this.maxTentativas = maxTentativas;
        this.janela = janela;
        this.bloqueio = bloqueio;
        this.relogio = relogio;
    }

    /** @throws MuitasTentativasException se a chave estiver bloqueada */
    public void verificar(String chave) {
        Registro registro = registros.get(chave);
        Instant agora = relogio.instant();
        if (registro != null && registro.bloqueadoAte() != null && agora.isBefore(registro.bloqueadoAte())) {
            long millis = Duration.between(agora, registro.bloqueadoAte()).toMillis();
            throw new MuitasTentativasException((millis + 999) / 1000);
        }
    }

    public void registrarFalha(String chave) {
        Instant agora = relogio.instant();
        // compute é atômico: duas falhas ao mesmo tempo não se perdem.
        registros.compute(chave, (k, atual) -> {
            boolean recomeca = atual == null || agora.isAfter(atual.inicioJanela().plus(janela))
                    || (atual.bloqueadoAte() != null && !agora.isBefore(atual.bloqueadoAte()));
            int falhas = recomeca ? 1 : atual.falhas() + 1;
            Instant inicio = recomeca ? agora : atual.inicioJanela();
            return new Registro(falhas, inicio, falhas >= maxTentativas ? agora.plus(bloqueio) : null);
        });
        limparAntigos(agora);
    }

    public void registrarSucesso(String chave) {
        registros.remove(chave);
    }

    // Evita que o mapa cresça para sempre com chaves velhas.
    private void limparAntigos(Instant agora) {
        if (registros.size() < 10_000) {
            return;
        }
        registros.entrySet().removeIf(e -> {
            Registro r = e.getValue();
            Instant fim = r.bloqueadoAte() != null ? r.bloqueadoAte() : r.inicioJanela().plus(janela);
            return agora.isAfter(fim);
        });
    }
}
