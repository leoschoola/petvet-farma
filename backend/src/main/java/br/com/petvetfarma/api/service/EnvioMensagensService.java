package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.porta.MensageiroWhatsApp;
import br.com.petvetfarma.api.porta.NumeroInvalidoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Leva a fila até o WhatsApp. De propósito sem {@code @Transactional}: a chamada externa pode demorar, e uma
 * transação aberta seguraria conexão e travas do banco durante a espera. São três passos:
 * reservar (transação) → enviar (sem transação) → gravar o resultado (transação).
 */
@Service
public class EnvioMensagensService {

    private static final Logger log = LoggerFactory.getLogger(EnvioMensagensService.class);
    static final int LOTE = 20;

    private final MensagemService mensagemService;
    private final MensageiroWhatsApp whatsApp;

    public EnvioMensagensService(MensagemService mensagemService, MensageiroWhatsApp whatsApp) {
        this.mensagemService = mensagemService;
        this.whatsApp = whatsApp;
    }

    /** @return quantas mensagens foram reservadas nesta rodada (0 = fila vazia) */
    public int enviarLote() {
        List<MensagemService.Envio> lote = mensagemService.reservar(LOTE);
        for (MensagemService.Envio envio : lote) {
            enviar(envio);
        }
        return lote.size();
    }

    private void enviar(MensagemService.Envio envio) {
        try {
            whatsApp.enviar(envio.telefone(), envio.texto(), envio.chave());
        } catch (NumeroInvalidoException e) {
            log.warn("mensagem {}: número inválido", envio.id());
            mensagemService.falhar(envio, e.getMessage());
            return;
        } catch (RuntimeException e) {
            log.warn("mensagem {}: tentativa {} falhou ({})", envio.id(), envio.tentativa(), e.getClass().getSimpleName());
            mensagemService.tentarDepois(envio);
            return;
        }
        mensagemService.confirmar(envio);
    }
}
