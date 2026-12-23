package br.com.petvetfarma.api.porta;

import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.Usuario;

/** Porta de avisos ao cliente. Grava no app e na fila do WhatsApp, na transação de quem chamou. */
public interface Notificador {
    void notificar(Usuario destinatario, String texto, Pedido pedido);
}
