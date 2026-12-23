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
    void tokenGeradoDevolveOIdDoUsuario() {
        assertThat(jwt.extrairUsuarioId(jwt.gerarToken(usuario()))).isEqualTo(42L);
    }

    @Test
    void tokenAdulteradoEhRecusado() {
        String token = jwt.gerarToken(usuario());
        // Troca um caractere do meio do conteúdo: a assinatura deixa de bater.
        int meio = token.indexOf('.') + 5;
        char trocado = token.charAt(meio) == 'A' ? 'B' : 'A';
        String adulterado = token.substring(0, meio) + trocado + token.substring(meio + 1);

        assertThatThrownBy(() -> jwt.extrairUsuarioId(adulterado)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenDeOutraChaveEhRecusado() {
        JwtService outro = new JwtService("b3V0cm8tc2VncmVkby1jb20tbWFpcy1kZS0zMi1ieXRlcy0hIQ==", 60);

        assertThatThrownBy(() -> jwt.extrairUsuarioId(outro.gerarToken(usuario()))).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenExpiradoEhRecusado() {
        JwtService expiraNaHora = new JwtService(SEGREDO, -1);

        assertThatThrownBy(() -> jwt.extrairUsuarioId(expiraNaHora.gerarToken(usuario())))
                .isInstanceOf(JwtException.class);
    }
}
