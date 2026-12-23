package br.com.petvetfarma.api.model;

/**
 * Os quatro perfis de acesso. O Spring Security compara com o prefixo ROLE_:
 * {@code hasRole('DONO')} procura a authority {@code ROLE_DONO}.
 */
public enum Perfil {
    DONO,
    FUNCIONARIO,
    VETERINARIO,
    CLIENTE;

    /** Quem trabalha na loja (atende qualquer cliente). */
    public boolean ehEquipe() {
        return this != CLIENTE;
    }
}
