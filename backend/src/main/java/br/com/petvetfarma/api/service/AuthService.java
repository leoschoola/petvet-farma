package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.CadastroClienteRequestDTO;
import br.com.petvetfarma.api.dto.LoginRequestDTO;
import br.com.petvetfarma.api.dto.LoginResponseDTO;
import br.com.petvetfarma.api.dto.TrocarSenhaRequestDTO;
import br.com.petvetfarma.api.dto.UsuarioResponseDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.CredenciaisInvalidasException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClienteMapper;
import br.com.petvetfarma.api.mapper.UsuarioMapper;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.JwtService;
import br.com.petvetfarma.api.security.LoginTentativasService;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import br.com.petvetfarma.api.validacao.Documentos;
import br.com.petvetfarma.api.validacao.SenhaValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final ClienteRepository clienteRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final LoginTentativasService loginTentativas;
    private final UsuarioLogadoService usuarioLogadoService;
    private final ConferenciaDeSenhaService conferenciaDeSenha;
    private final UsuarioMapper usuarioMapper;
    private final ClienteMapper clienteMapper;

    /**
     * Hash BCrypt de uma senha qualquer. Quando o email não existe, comparamos a senha com ele
     * mesmo assim: a resposta demora o mesmo tempo, e o atacante não descobre pelo cronômetro
     * quais emails têm conta (ataque de tempo).
     */
    private final String hashFicticio;

    public AuthService(UsuarioRepository usuarioRepository, ClienteRepository clienteRepository,
                       PasswordEncoder passwordEncoder, JwtService jwtService, LoginTentativasService loginTentativas,
                       UsuarioLogadoService usuarioLogadoService, ConferenciaDeSenhaService conferenciaDeSenha,
                       UsuarioMapper usuarioMapper, ClienteMapper clienteMapper) {
        this.usuarioRepository = usuarioRepository;
        this.clienteRepository = clienteRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.loginTentativas = loginTentativas;
        this.usuarioLogadoService = usuarioLogadoService;
        this.conferenciaDeSenha = conferenciaDeSenha;
        this.usuarioMapper = usuarioMapper;
        this.clienteMapper = clienteMapper;
        this.hashFicticio = passwordEncoder.encode("senha-que-ninguem-usa");
    }

    @Transactional(readOnly = true)
    public LoginResponseDTO login(LoginRequestDTO dto, String ip) {
        String email = normalizarEmail(dto.email());
        // Conta a tentativa ANTES de conferir a senha (ver LoginTentativasService).
        loginTentativas.registrarTentativa(ip, email);

        Usuario usuario = usuarioRepository.findByEmail(email).orElse(null);
        String hash = usuario != null ? usuario.getSenhaHash() : hashFicticio;
        // Senha com mais de 72 bytes nunca foi aceita no cadastro: é errada por definição.
        boolean senhaConfere = SenhaValidator.cabeNoBcrypt(dto.senha()) && passwordEncoder.matches(dto.senha(), hash);

        // Usuário inexistente, senha errada e conta desativada recebem a MESMA resposta.
        if (usuario == null || !senhaConfere || !usuario.isAtivo()) {
            throw new CredenciaisInvalidasException();
        }
        loginTentativas.registrarSucesso(ip, email);
        return new LoginResponseDTO(jwtService.gerarToken(usuario), paraResponse(usuario));
    }

    /**
     * Cadastro pelo app. Cria o usuário (perfil CLIENTE) e o cliente na mesma transação:
     * se o segundo INSERT falhar, o primeiro é desfeito (rollback) e nada fica pela metade.
     */
    @Transactional
    public LoginResponseDTO cadastrarCliente(CadastroClienteRequestDTO dto) {
        String email = normalizarEmail(dto.email());
        String cpf = Documentos.apenasDigitos(dto.cpf());

        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflitoException("email já cadastrado");
        }
        if (clienteRepository.existsByCpf(cpf)) {
            // Não ligamos a conta a um cadastro do balcão automaticamente (ver decisão 0003).
            throw new ConflitoException("cpf já cadastrado na loja, peça no balcão para ativar sua conta");
        }

        Usuario usuario = usuarioRepository.save(
                new Usuario(dto.nome().trim(), email, passwordEncoder.encode(dto.senha()), Perfil.CLIENTE, null));

        Cliente cliente = new Cliente(dto.nome().trim(), cpf, Documentos.apenasDigitos(dto.telefone()), email,
                clienteMapper.paraEndereco(dto.endereco()));
        cliente.definirConsentimentoWhatsapp(Boolean.TRUE.equals(dto.consentimentoWhatsapp()));
        cliente.vincularUsuario(usuario);
        clienteRepository.save(cliente);

        return new LoginResponseDTO(jwtService.gerarToken(usuario),
                usuarioMapper.paraResponse(usuario, cliente.getId()));
    }

    /** Soma 1 na versão da credencial: todo token emitido antes para de valer. Por isso devolve um novo. */
    @Transactional
    public LoginResponseDTO trocarSenha(TrocarSenhaRequestDTO dto, String ip) {
        Usuario usuario = conferenciaDeSenha.conferir(dto.senhaAtual(), ip);
        if (dto.novaSenha().equals(dto.senhaAtual())) {
            throw new RegraNegocioException("a nova senha precisa ser diferente da atual");
        }
        usuario.trocarSenha(passwordEncoder.encode(dto.novaSenha()));
        return new LoginResponseDTO(jwtService.gerarToken(usuario), paraResponse(usuario));
    }

    @Transactional(readOnly = true)
    public UsuarioResponseDTO eu() {
        UsuarioLogado logado = usuarioLogadoService.atual();
        // O filtro já garantiu que o usuário existe e está ativo.
        return paraResponse(usuarioRepository.getReferenceById(logado.id()));
    }

    private UsuarioResponseDTO paraResponse(Usuario usuario) {
        Long clienteId = usuario.getPerfil() == Perfil.CLIENTE
                ? clienteRepository.findByUsuarioId(usuario.getId()).map(Cliente::getId).orElse(null)
                : null;
        return usuarioMapper.paraResponse(usuario, clienteId);
    }

    static String normalizarEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
