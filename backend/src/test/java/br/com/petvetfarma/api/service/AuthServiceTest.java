package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.CadastroClienteRequestDTO;
import br.com.petvetfarma.api.dto.EnderecoDTO;
import br.com.petvetfarma.api.dto.LoginRequestDTO;
import br.com.petvetfarma.api.dto.TrocarSenhaRequestDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.CredenciaisInvalidasException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClienteMapper;
import br.com.petvetfarma.api.mapper.UsuarioMapper;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.JwtService;
import br.com.petvetfarma.api.security.LoginTentativasService;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private JwtService jwtService;
    @Mock private LoginTentativasService loginTentativas;
    @Mock private UsuarioLogadoService usuarioLogadoService;
    @Mock private ConferenciaDeSenhaService conferenciaDeSenha;

    // Custo 4 (o mínimo) só para o teste rodar rápido. Em produção o padrão é 10.
    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private AuthService service;

    @BeforeEach
    void criar() {
        service = new AuthService(usuarioRepository, clienteRepository, encoder, jwtService, loginTentativas,
                usuarioLogadoService, conferenciaDeSenha, new UsuarioMapper(), new ClienteMapper());
    }

    private Usuario usuario(boolean ativo) {
        Usuario u = new Usuario("Bruno", "bruno@x.com", encoder.encode("senha-certa"), Perfil.FUNCIONARIO, null);
        u.definirIdParaTeste(7L);
        u.setAtivo(ativo);
        return u;
    }

    @Test
    void loginComSenhaCertaDevolveTokenEZeraTentativas() {
        when(usuarioRepository.findByEmail("bruno@x.com")).thenReturn(Optional.of(usuario(true)));
        when(jwtService.gerarToken(any())).thenReturn("token");

        var resposta = service.login(new LoginRequestDTO("  Bruno@X.com ", "senha-certa"), "1.1.1.1");

        assertThat(resposta.token()).isEqualTo("token");
        assertThat(resposta.usuario().perfil()).isEqualTo(Perfil.FUNCIONARIO);
        verify(loginTentativas).registrarTentativa("1.1.1.1", "bruno@x.com");
        verify(loginTentativas).registrarSucesso("1.1.1.1", "bruno@x.com");
    }

    @Test
    void senhaErradaContaFalhaEDevolveMensagemGenerica() {
        when(usuarioRepository.findByEmail("bruno@x.com")).thenReturn(Optional.of(usuario(true)));

        assertThatThrownBy(() -> service.login(new LoginRequestDTO("bruno@x.com", "errada"), "1.1.1.1"))
                .isInstanceOf(CredenciaisInvalidasException.class)
                .hasMessage("email ou senha inválidos");
        verify(loginTentativas).registrarTentativa("1.1.1.1", "bruno@x.com");
        verify(loginTentativas, never()).registrarSucesso(any(), any());
    }

    @Test
    void senhaMaiorQue72BytesEhRecusadaSemErro500() {
        when(usuarioRepository.findByEmail("bruno@x.com")).thenReturn(Optional.of(usuario(true)));

        assertThatThrownBy(() -> service.login(new LoginRequestDTO("bruno@x.com", "ç".repeat(50)), "1.1.1.1"))
                .isInstanceOf(CredenciaisInvalidasException.class);
    }

    @Test
    void emailInexistenteRecebeAMesmaRespostaQueSenhaErrada() {
        when(usuarioRepository.findByEmail("ninguem@x.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequestDTO("ninguem@x.com", "qualquer"), "1.1.1.1"))
                .isInstanceOf(CredenciaisInvalidasException.class)
                .hasMessage("email ou senha inválidos");
    }

    @Test
    void contaDesativadaNaoEntraMesmoComSenhaCerta() {
        when(usuarioRepository.findByEmail("bruno@x.com")).thenReturn(Optional.of(usuario(false)));

        assertThatThrownBy(() -> service.login(new LoginRequestDTO("bruno@x.com", "senha-certa"), "1.1.1.1"))
                .isInstanceOf(CredenciaisInvalidasException.class);
        verify(jwtService, never()).gerarToken(any());
    }

    @Test
    void trocarSenhaGravaHashNovoESobeAVersaoDaCredencial() {
        Usuario u = usuario(true);
        when(conferenciaDeSenha.conferir("senha-certa", "1.1.1.1")).thenReturn(u);
        when(jwtService.gerarToken(u)).thenReturn("token-novo");

        var resposta = service.trocarSenha(new TrocarSenhaRequestDTO("senha-certa", "senha-nova-1"), "1.1.1.1");

        assertThat(resposta.token()).isEqualTo("token-novo");
        assertThat(encoder.matches("senha-nova-1", u.getSenhaHash())).isTrue();
        assertThat(u.getCredencialVersao()).isEqualTo(1);
    }

    @Test
    void novaSenhaIgualAAtualEhRecusada() {
        Usuario u = usuario(true);
        when(conferenciaDeSenha.conferir("senha-certa", "1.1.1.1")).thenReturn(u);

        assertThatThrownBy(() -> service.trocarSenha(new TrocarSenhaRequestDTO("senha-certa", "senha-certa"), "1.1.1.1"))
                .isInstanceOf(RegraNegocioException.class).hasMessage("a nova senha precisa ser diferente da atual");
        assertThat(u.getCredencialVersao()).isZero();
    }

    private CadastroClienteRequestDTO cadastro() {
        return new CadastroClienteRequestDTO("Ana", "ana@x.com", "12345678", "123.456.789-09", "(11) 90000-0001",
                new EnderecoDTO("05815-000", "Rua A", "1", null, "Bairro", "São Paulo", "sp"), true);
    }

    @Test
    void cadastroComEmailRepetidoDaConflito() {
        when(usuarioRepository.existsByEmail("ana@x.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrarCliente(cadastro()))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("email já cadastrado");
    }

    @Test
    void cadastroComCpfDoBalcaoNaoLigaAContaSozinho() {
        when(clienteRepository.existsByCpf("12345678909")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrarCliente(cadastro()))
                .isInstanceOf(ConflitoException.class)
                .hasMessageContaining("peça no balcão");
        verify(usuarioRepository, never()).save(any());
    }
}
