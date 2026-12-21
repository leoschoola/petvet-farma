package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.Usuario;

/** Porta de avisos ao cliente. Hoje só grava no app; na Fase 6 ganha WhatsApp via outbox. */
public interface Notificador {
    void notificar(Usuario destinatario, String texto, Pedido pedido);
}
