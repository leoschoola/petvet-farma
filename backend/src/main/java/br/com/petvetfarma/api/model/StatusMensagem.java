package br.com.petvetfarma.api.model;

/** PENDENTE → ENVIANDO → ENVIADA, ou volta para PENDENTE (tenta de novo), FALHOU ou CANCELADA. */
public enum StatusMensagem {
    PENDENTE, ENVIANDO, ENVIADA, FALHOU, CANCELADA
}
