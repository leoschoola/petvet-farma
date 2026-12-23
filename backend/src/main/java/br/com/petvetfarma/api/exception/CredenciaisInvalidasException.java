package br.com.petvetfarma.api.exception;

/**
 * Email ou senha errados. Respondida como 401 com mensagem fixa: dizer "email não existe"
 * ajudaria um atacante a descobrir quem tem conta (enumeração de usuários).
 */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("email ou senha inválidos");
    }
}
