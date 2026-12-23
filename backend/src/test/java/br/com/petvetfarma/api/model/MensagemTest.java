package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MensagemTest {

    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 23, 10, 0);

    private final Cliente cliente = cliente(true);
    private final Mensagem mensagem = new Mensagem(cliente, TipoMensagem.VACINA, "vacina:1", "oi", AGORA);

    private static Cliente cliente(boolean aceita) {
        Cliente c = new Cliente("Ana", "12345678909", "11900000001", null,
                new Cliente.Endereco("05815000", "Rua A", "1", null, "Bairro", "São Paulo", "SP"));
        c.definirConsentimentoWhatsapp(aceita);
        return c;
    }

    @Test
    void esperaCadaVezMaisEDesisteDepoisDaQuintaTentativa() {
        LocalDateTime agora = AGORA;
        long[] minutos = {1, 5, 20, 60};
        for (long espera : minutos) {
            assertThat(mensagem.reservarParaEnvio(agora)).isTrue();
            mensagem.agendarNovaTentativa(agora);
            assertThat(mensagem.getStatus()).isEqualTo(StatusMensagem.PENDENTE);
            assertThat(mensagem.getProximaTentativaEm()).isEqualTo(agora.plusMinutes(espera));
            agora = mensagem.getProximaTentativaEm();
        }
        assertThat(mensagem.reservarParaEnvio(agora)).isTrue();
        mensagem.agendarNovaTentativa(agora);

        assertThat(mensagem.getStatus()).isEqualTo(StatusMensagem.FALHOU);
        assertThat(mensagem.getTentativas()).isEqualTo(5);
    }

    @Test
    void quemRetirouOConsentimentoNaoRecebeNemOQueJaEstavaNaFila() {
        cliente.definirConsentimentoWhatsapp(false);

        assertThat(mensagem.reservarParaEnvio(AGORA)).isFalse();
        assertThat(mensagem.getStatus()).isEqualTo(StatusMensagem.CANCELADA);
    }

    @Test
    void mensagemVelhaECanceladaEmVezDeChegarAtrasada() {
        assertThat(mensagem.reservarParaEnvio(AGORA.plusDays(2).plusMinutes(1))).isFalse();
        assertThat(mensagem.getStatus()).isEqualTo(StatusMensagem.CANCELADA);
    }

    @Test
    void soReabreOQueFalhou() {
        assertThatThrownBy(() -> mensagem.reabrir(AGORA)).isInstanceOf(RegraNegocioException.class);

        mensagem.reservarParaEnvio(AGORA);
        mensagem.falharDeVez("número inválido");
        assertThatThrownBy(() -> mensagem.reabrir(AGORA.plusDays(5))).as("texto velho").isInstanceOf(RegraNegocioException.class);
        mensagem.reabrir(AGORA.plusDays(1));

        assertThat(mensagem.getStatus()).isEqualTo(StatusMensagem.PENDENTE);
        assertThat(mensagem.getTentativas()).isZero();
        assertThat(mensagem.reservarParaEnvio(AGORA.plusDays(1))).isTrue();
    }
}
