package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.model.Notificacao;
import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.NotificacaoRepository;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/** Grava o aviso na mesma transação do pedido: se o pedido for desfeito, o aviso também some. */
@Component
public class NotificadorNoApp implements Notificador {

    private final NotificacaoRepository repository;
    private final Clock relogio;

    public NotificadorNoApp(NotificacaoRepository repository, Clock relogio) {
        this.repository = repository;
        this.relogio = relogio;
    }

    @Override
    public void notificar(Usuario destinatario, String texto, Pedido pedido) {
        if (destinatario == null) {
            return; // cliente cadastrado só no balcão, sem login: não tem onde ver o aviso
        }
        repository.save(new Notificacao(destinatario, texto, pedido, LocalDateTime.now(relogio)));
    }
}
