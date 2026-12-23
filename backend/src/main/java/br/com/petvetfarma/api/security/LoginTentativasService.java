package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.exception.MuitasTentativasException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Proteção contra força bruta no login, com dois limites:
 * <ul>
 *   <li><b>IP + email</b> (padrão 5 tentativas): quem erra a própria senha é bloqueado só no
 *       próprio IP, sem trancar a conta para todo mundo.</li>
 *   <li><b>só email</b> (padrão 20): segura quem troca de IP a cada tentativa para atacar uma
 *       conta. O preço: um atacante pode trancar uma conta por 15 minutos. Aceitamos (decisão 0003).</li>
 * </ul>
 *
 * <p>A tentativa é contada ANTES de conferir a senha, num passo atômico ({@code compute}).
 * Se contássemos só depois de errar, 200 requisições paralelas passariam todas pela checagem
 * enquanto o contador ainda está em zero, porque o BCrypt demora. Quem acerta a senha zera
 * os contadores.</p>
 *
 * <p>Os contadores ficam num cache Caffeine em memória, com tamanho máximo e expiração: uma
 * enxurrada de emails inventados não consegue encher a memória. Com várias instâncias da API,
 * o lugar certo seria um Redis.</p>
 */
@Service
public class LoginTentativasService {

    private record Registro(int tentativas, Instant inicioJanela, Instant bloqueadoAte) {
    }

    private static final long MAX_CHAVES = 100_000;

    private final Cache<String, Registro> registros;
    private final int maxPorIpEmail;
    private final int maxPorEmail;
    private final Duration janela;
    private final Duration bloqueio;
    private final Clock relogio;

    @Autowired
    public LoginTentativasService(@Value("${app.login.max-tentativas:5}") int maxPorIpEmail,
                                  @Value("${app.login.max-tentativas-por-email:20}") int maxPorEmail,
                                  @Value("${app.login.janela-minutos:15}") long janelaMinutos,
                                  @Value("${app.login.bloqueio-minutos:15}") long bloqueioMinutos) {
        this(maxPorIpEmail, maxPorEmail, Duration.ofMinutes(janelaMinutos), Duration.ofMinutes(bloqueioMinutos),
                Clock.systemUTC());
    }

    /** Para testes: o relógio controlável permite "avançar o tempo" sem esperar 15 minutos. */
    LoginTentativasService(int maxPorIpEmail, int maxPorEmail, Duration janela, Duration bloqueio, Clock relogio) {
        this.maxPorIpEmail = maxPorIpEmail;
        this.maxPorEmail = maxPorEmail;
        this.janela = janela;
        this.bloqueio = bloqueio;
        this.relogio = relogio;
        this.registros = Caffeine.newBuilder()
                .maximumSize(MAX_CHAVES)
                .expireAfterWrite(janela.plus(bloqueio))
                .ticker(() -> TimeUnit.MILLISECONDS.toNanos(relogio.millis()))
                .build();
    }

    /**
     * Conta uma tentativa de login para o IP e o email.
     *
     * @throws MuitasTentativasException se algum dos dois limites já foi atingido
     */
    public void registrarTentativa(String ip, String email) {
        Instant agora = relogio.instant();
        Instant bloqueioPorIp = contar("ip|" + ip + "|" + email, maxPorIpEmail, agora);
        Instant bloqueioPorEmail = contar("email|" + email, maxPorEmail, agora);
        Instant ate = maisTarde(bloqueioPorIp, bloqueioPorEmail);
        if (ate != null) {
            long millis = Duration.between(agora, ate).toMillis();
            throw new MuitasTentativasException((millis + 999) / 1000);
        }
    }

    /** Senha certa: zera os dois contadores. */
    public void registrarSucesso(String ip, String email) {
        registros.invalidate("ip|" + ip + "|" + email);
        registros.invalidate("email|" + email);
    }

    /** Soma 1 tentativa de forma atômica. Devolve até quando a chave está bloqueada, ou null. */
    private Instant contar(String chave, int maximo, Instant agora) {
        Registro registro = registros.asMap().compute(chave, (k, atual) -> {
            if (atual != null && atual.bloqueadoAte() != null && agora.isBefore(atual.bloqueadoAte())) {
                return atual; // ainda bloqueada: não conta de novo nem estende o bloqueio
            }
            boolean recomeca = atual == null || atual.bloqueadoAte() != null
                    || !agora.isBefore(atual.inicioJanela().plus(janela));
            if (recomeca) {
                return new Registro(1, agora, null);
            }
            if (atual.tentativas() >= maximo) {
                return new Registro(atual.tentativas(), atual.inicioJanela(), agora.plus(bloqueio));
            }
            return new Registro(atual.tentativas() + 1, atual.inicioJanela(), null);
        });
        return registro.bloqueadoAte();
    }

    private static Instant maisTarde(Instant a, Instant b) {
        if (a == null) return b;
        if (b == null) return a;
        return a.isAfter(b) ? a : b;
    }
}
