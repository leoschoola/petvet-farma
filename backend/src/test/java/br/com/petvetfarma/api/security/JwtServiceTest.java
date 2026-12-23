package br.com.petvetfarma.api.security;

import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static final String SEGREDO = "dGVzdGUtdGVzdGUtdGVzdGUtdGVzdGUtdGVzdGUtMTI=";

    private final JwtService jwt = new JwtService(SEGREDO, 60);

    private Usuario usuario() {
        Usuario u = new Usuario("Ana", "ana@x.com", "hash", Perfil.CLIENTE, null);
        u.definirIdParaTeste(42L);
        return u;
    }

    @Test
    void tokenGeradoDevolveOIdEAVersaoDaCredencial() {
        assertThat(jwt.ler(jwt.gerarToken(usuario()))).isEqualTo(new JwtService.Credencial(42L, 0));
    }

    @Test
    void trocarASenhaMudaAVersaoDoProximoToken() {
        Usuario u = usuario();
        u.trocarSenha("outro-hash");

        assertThat(jwt.ler(jwt.gerarToken(u)).versao()).isEqualTo(1);
    }

    @Test
    void tokenSemVersaoEhRecusado() {
        String antigo = io.jsonwebtoken.Jwts.builder().subject("42")
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(java.util.Base64.getDecoder().decode(SEGREDO))).compact();

        assertThatThrownBy(() -> jwt.ler(antigo)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenAdulteradoEhRecusado() {
        String token = jwt.gerarToken(usuario());
        // Troca um caractere do meio do conteúdo: a assinatura deixa de bater.
        int meio = token.indexOf('.') + 5;
        char trocado = token.charAt(meio) == 'A' ? 'B' : 'A';
        String adulterado = token.substring(0, meio) + trocado + token.substring(meio + 1);

        assertThatThrownBy(() -> jwt.ler(adulterado)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenDeOutraChaveEhRecusado() {
        JwtService outro = new JwtService("b3V0cm8tc2VncmVkby1jb20tbWFpcy1kZS0zMi1ieXRlcy0hIQ==", 60);

        assertThatThrownBy(() -> jwt.ler(outro.gerarToken(usuario()))).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenExpiradoEhRecusado() {
        JwtService expiraNaHora = new JwtService(SEGREDO, -1);

        assertThatThrownBy(() -> jwt.ler(expiraNaHora.gerarToken(usuario())))
                .isInstanceOf(JwtException.class);
    }
}
