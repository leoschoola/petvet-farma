package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.porta.MensageiroWhatsApp;
import br.com.petvetfarma.api.porta.NumeroInvalidoException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnvioMensagensServiceTest {

    @Mock private MensagemService mensagemService;
    @Mock private MensageiroWhatsApp whatsApp;
    @InjectMocks private EnvioMensagensService service;

    private static MensagemService.Envio envio(long id) {
        return new MensagemService.Envio(id, 1, "5511900000001", "oi", "chave:" + id);
    }

    @Test
    void umaFalhaNaoAtrapalhaAsOutrasECadaErroTemSeuDestino() {
        MensagemService.Envio ok = envio(1);
        MensagemService.Envio semRede = envio(2);
        MensagemService.Envio numeroErrado = envio(3);
        when(mensagemService.reservarProxima())
                .thenReturn(Optional.of(semRede), Optional.of(numeroErrado), Optional.of(ok), Optional.empty());
        doThrow(new IllegalStateException("fora do ar")).when(whatsApp).enviar(any(), any(), eq("chave:2"));
        doThrow(new NumeroInvalidoException()).when(whatsApp).enviar(any(), any(), eq("chave:3"));

        assertThat(service.enviarPendentes()).isEqualTo(3);

        verify(mensagemService, times(4)).reservarProxima();
        verify(mensagemService).tentarDepois(semRede);
        verify(mensagemService).falhar(eq(numeroErrado), any());
        verify(mensagemService).confirmar(ok);
        verifyNoMoreInteractions(mensagemService);
    }

    @Test
    void horarioComercialEDeSegundaASabadoDas9As19() {
        assertThat(MensagemService.horarioComercial(LocalDateTime.of(2026, 12, 23, 9, 0))).isTrue();
        assertThat(MensagemService.horarioComercial(LocalDateTime.of(2026, 12, 23, 8, 59))).isFalse();
        assertThat(MensagemService.horarioComercial(LocalDateTime.of(2026, 12, 23, 19, 0))).isFalse();
        assertThat(MensagemService.horarioComercial(LocalDateTime.of(2026, 12, 27, 12, 0))).isFalse(); // domingo
    }
}
