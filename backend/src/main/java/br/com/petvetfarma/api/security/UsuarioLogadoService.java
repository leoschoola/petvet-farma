package br.com.petvetfarma.api.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/** Dá aos services acesso a quem está logado, sem depender de HttpServletRequest. */
@Service
public class UsuarioLogadoService {

    /** @throws AuthenticationCredentialsNotFoundException (vira 401) se ninguém estiver logado */
    public UsuarioLogado atual() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado logado) {
            return logado;
        }
        throw new AuthenticationCredentialsNotFoundException("autenticação necessária");
    }
}
