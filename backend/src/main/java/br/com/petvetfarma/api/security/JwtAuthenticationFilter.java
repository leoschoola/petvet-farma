package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.repository.UsuarioRepository;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Roda uma vez por requisição, antes dos controllers. Lê o cabeçalho
 * {@code Authorization: Bearer <token>}, valida o token e registra quem está logado.
 *
 * <p>Não é {@code @Component} de propósito: o Spring Boot registraria o filtro duas vezes
 * (uma no servlet, outra na cadeia de segurança). Ele é criado no SecurityConfig.</p>
 *
 * <p>Token ausente ou inválido não interrompe nada: a requisição segue como anônima e,
 * se a rota exigir login, o {@link RespostaNaoAutenticado} responde 401.</p>
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String PREFIXO = "Bearer ";

    private final JwtService jwtService;
    private final UsuarioRepository usuarioRepository;

    public JwtAuthenticationFilter(JwtService jwtService, UsuarioRepository usuarioRepository) {
        this.jwtService = jwtService;
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String cabecalho = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecalho != null && cabecalho.startsWith(PREFIXO)) {
            try {
                JwtService.Credencial credencial = jwtService.ler(cabecalho.substring(PREFIXO.length()).trim());
                // Busca no banco a cada requisição: quem foi desativado pelo dono perde o acesso
                // na hora, sem esperar o token expirar. O perfil também vem do banco, não do token.
                // A versão também: trocar a senha derruba os tokens antigos, inclusive um que tenha sido roubado.
                usuarioRepository.findById(credencial.usuarioId())
                        .filter(usuario -> usuario.isAtivo() && usuario.getCredencialVersao() == credencial.versao())
                        .ifPresent(usuario -> {
                            UsuarioLogado logado = new UsuarioLogado(usuario.getId(), usuario.getPerfil());
                            var autenticacao = new UsernamePasswordAuthenticationToken(logado, null,
                                    List.of(new SimpleGrantedAuthority("ROLE_" + usuario.getPerfil().name())));
                            SecurityContext contexto = SecurityContextHolder.createEmptyContext();
                            contexto.setAuthentication(autenticacao);
                            SecurityContextHolder.setContext(contexto);
                        });
            } catch (JwtException | IllegalArgumentException tokenInvalido) {
                // Segue como anônimo. Sem log do token: ele é uma credencial.
            }
        }
        chain.doFilter(request, response);
    }
}
