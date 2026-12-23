package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.model.Usuario;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.util.Date;

/**
 * Gera e valida os tokens JWT.
 *
 * <p>Um JWT tem três partes separadas por ponto: cabeçalho, conteúdo (claims) e assinatura.
 * O conteúdo é só Base64, qualquer um consegue ler: por isso não colocamos nada sensível nele.
 * A segurança está na assinatura: sem a chave secreta, ninguém consegue alterar o conteúdo
 * (trocar CLIENTE por DONO, por exemplo) sem invalidar o token.</p>
 */
@Service
public class JwtService {

    private static final String VERSAO = "versao";

    private final SecretKey chave;
    private final Duration validade;

    public JwtService(@Value("${jwt.secret}") String segredoBase64,
                      @Value("${jwt.validade-minutos}") long validadeMinutos) {
        // hmacShaKeyFor recusa chaves com menos de 256 bits (32 bytes).
        this.chave = Keys.hmacShaKeyFor(Decoders.BASE64.decode(segredoBase64));
        this.validade = Duration.ofMinutes(validadeMinutos);
    }

    /** O que interessa do token depois de conferido. */
    public record Credencial(Long usuarioId, int versao) {
    }

    public String gerarToken(Usuario usuario) {
        Date agora = new Date();
        return Jwts.builder()
                .subject(String.valueOf(usuario.getId()))
                .claim("perfil", usuario.getPerfil().name())
                .claim(VERSAO, usuario.getCredencialVersao())
                .issuedAt(agora)
                .expiration(new Date(agora.getTime() + validade.toMillis()))
                .signWith(chave)
                .compact();
    }

    /**
     * Confere assinatura e validade e devolve de quem é o token e a versão da credencial.
     *
     * @throws JwtException se o token foi adulterado, está expirado ou mal formado
     */
    public Credencial ler(String token) {
        Claims claims = Jwts.parser().verifyWith(chave).build().parseSignedClaims(token).getPayload();
        Integer versao = claims.get(VERSAO, Integer.class);
        if (versao == null) {
            throw new JwtException("token sem versão da credencial");
        }
        return new Credencial(Long.valueOf(claims.getSubject()), versao);
    }
}
