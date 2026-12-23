package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.model.Perfil;

/**
 * O "principal" da requisição: quem está logado. O filtro JWT coloca este objeto no
 * SecurityContext, e o service o lê para as regras de posse.
 */
public record UsuarioLogado(Long id, Perfil perfil) {
}
