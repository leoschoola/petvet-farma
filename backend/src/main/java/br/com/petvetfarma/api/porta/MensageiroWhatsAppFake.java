package br.com.petvetfarma.api.porta;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * WhatsApp de mentira: não envia nada para ninguém, só registra que "enviou". Telefone terminado em 0000 simula
 * um número inválido, para a demonstração e os testes mostrarem a falha.
 */
@Component
public class MensageiroWhatsAppFake implements MensageiroWhatsApp {

    private static final Logger log = LoggerFactory.getLogger(MensageiroWhatsAppFake.class);

    @Override
    public void enviar(String telefone, String texto, String chave) {
        if (telefone.endsWith("0000")) {
            throw new NumeroInvalidoException();
        }
        // Só a chave: telefone e texto são dados pessoais e não vão para o log.
        log.info("WhatsApp simulado: {}", chave);
    }
}
