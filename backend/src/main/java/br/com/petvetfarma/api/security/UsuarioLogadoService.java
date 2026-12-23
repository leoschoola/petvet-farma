package br.com.petvetfarma.api.security;

import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.util.Optional;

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

    /** Para rotas públicas que mostram mais coisas a quem está logado (ex.: produto inativo para a equipe). */
    public Optional<UsuarioLogado> opcional() {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof UsuarioLogado logado) {
            return Optional.of(logado);
        }
        return Optional.empty();
    }
}
