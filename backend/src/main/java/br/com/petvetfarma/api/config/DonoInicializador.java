package br.com.petvetfarma.api.config;

import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Locale;

/**
 * Cria o primeiro DONO na subida da aplicação, a partir de variáveis de ambiente.
 * Resolve o "ovo e a galinha": só o dono cadastra a equipe, mas alguém precisa criar o dono.
 * Nunca há senha no código: sem DONO_EMAIL e DONO_SENHA, nada é criado.
 */
@Component
public class DonoInicializador implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DonoInicializador.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String senha;
    private final String nome;

    public DonoInicializador(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                             @Value("${app.dono.email:}") String email,
                             @Value("${app.dono.senha:}") String senha,
                             @Value("${app.dono.nome:Dono}") String nome) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.email = email.trim().toLowerCase(Locale.ROOT);
        this.senha = senha;
        this.nome = nome;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || senha.isBlank() || usuarioRepository.existsByEmail(email)) {
            return;
        }
        usuarioRepository.save(new Usuario(nome, email, passwordEncoder.encode(senha), Perfil.DONO, null));
        log.info("Conta do dono criada a partir de DONO_EMAIL");
    }
}
