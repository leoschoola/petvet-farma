package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.model.Notificacao;
import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.TipoMensagem;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.NotificacaoRepository;
import br.com.petvetfarma.api.service.MensagemService;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Grava o aviso na mesma transação do pedido: se o pedido for desfeito, o aviso também some. Vale para os dois
 * caminhos: a lista de avisos do app e a fila do WhatsApp (outbox, decisão 0008).
 */
@Component
public class NotificadorDePedidos implements Notificador {

    private final NotificacaoRepository repository;
    private final MensagemService mensagemService;
    private final Clock relogio;

    public NotificadorDePedidos(NotificacaoRepository repository, MensagemService mensagemService, Clock relogio) {
        this.repository = repository;
        this.mensagemService = mensagemService;
        this.relogio = relogio;
    }

    @Override
    public void notificar(Usuario destinatario, String texto, Pedido pedido) {
        if (destinatario != null) { // cliente sem login não tem onde ver o aviso do app
            repository.save(new Notificacao(destinatario, texto, pedido, LocalDateTime.now(relogio)));
        }
        mensagemService.enfileirar(pedido.getCliente(), TipoMensagem.PEDIDO,
                "pedido:" + pedido.getId() + ":" + pedido.getStatus(), "PetVet Farma: " + texto);
    }
}
