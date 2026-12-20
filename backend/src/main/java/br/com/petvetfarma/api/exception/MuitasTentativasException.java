package br.com.petvetfarma.api.exception;

/** Login bloqueado por excesso de senhas erradas. Respondida como 429 com o cabeçalho Retry-After. */
public class MuitasTentativasException extends RuntimeException {

    private final long segundosRestantes;

    public MuitasTentativasException(long segundosRestantes) {
        super("muitas tentativas de login, tente novamente em " + Math.max(1, (segundosRestantes + 59) / 60) + " minuto(s)");
        this.segundosRestantes = segundosRestantes;
    }

    public long getSegundosRestantes() {
        return segundosRestantes;
    }
}
