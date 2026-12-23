package br.com.petvetfarma.api.integracao;

import br.com.petvetfarma.api.CpfFixture;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.JwtService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

/**
 * Base dos testes de integração: aplicação inteira (controllers, services, segurança, Flyway)
 * contra um PostgreSQL real. O MockMvc faz requisições HTTP sem abrir porta de rede.
 *
 * <p>O banco é compartilhado entre os testes, então cada teste cria os próprios dados com
 * email e CPF únicos, em vez de depender de uma ordem de execução.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresContainerConfig.class)
public abstract class IntegracaoBase {

    protected static final String SENHA = "senha-de-teste";

    @Autowired protected MockMvc mockMvc;
    @Autowired protected UsuarioRepository usuarioRepository;
    @Autowired protected ClienteRepository clienteRepository;
    @Autowired protected PasswordEncoder passwordEncoder;
    @Autowired protected JwtService jwtService;

    protected Usuario criarUsuario(Perfil perfil) {
        String email = perfil.name().toLowerCase() + "-" + UUID.randomUUID() + "@teste.dev";
        return usuarioRepository.save(new Usuario("Pessoa " + perfil, email, passwordEncoder.encode(SENHA), perfil,
                perfil == Perfil.VETERINARIO ? "CRMV-SP 1" : null));
    }

    protected Cliente criarClienteComConta() {
        Usuario usuario = criarUsuario(Perfil.CLIENTE);
        Cliente cliente = new Cliente("Cliente Teste", CpfFixture.novo(), "11900000000", usuario.getEmail(),
                new Cliente.Endereco("05815000", "Rua A", "1", null, "Bairro", "São Paulo", "SP"));
        cliente.vincularUsuario(usuario);
        return clienteRepository.save(cliente);
    }

    protected String bearer(Usuario usuario) {
        return "Bearer " + jwtService.gerarToken(usuario);
    }

    protected String bearer(Cliente cliente) {
        return bearer(cliente.getUsuario());
    }

    protected static String enderecoJson() {
        return """
                {"cep":"05815-000","logradouro":"Rua José Barros Magaldi","numero":"10","bairro":"Jardim São João",
                 "cidade":"São Paulo","uf":"sp"}""";
    }
}
