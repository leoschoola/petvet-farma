package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.exception.AcessoNegadoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.LoginTentativasService;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import br.com.petvetfarma.api.validacao.SenhaValidator;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pede a senha de novo antes de uma ação sensível (trocar a senha, excluir um cadastro). O token sozinho prova que
 * alguém entrou, não que é a pessoa certa agora: o celular pode ter ficado desbloqueado no balcão.
 */
@Service
public class ConferenciaDeSenhaService {

    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final PasswordEncoder passwordEncoder;
    private final LoginTentativasService loginTentativas;

    public ConferenciaDeSenhaService(UsuarioRepository usuarioRepository, UsuarioLogadoService usuarioLogadoService,
                                     PasswordEncoder passwordEncoder, LoginTentativasService loginTentativas) {
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.passwordEncoder = passwordEncoder;
        this.loginTentativas = loginTentativas;
    }

    /**
     * Usa os mesmos contadores do login: sem isso, quem roubasse um token testaria senhas aqui à vontade.
     * Responde 422 e não 401, porque a sessão continua válida (o front trata 401 como "entre de novo").
     *
     * @return o usuário logado, gerenciado pela transação de quem chamou
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Usuario conferir(String senha, String ip) {
        // Com a trava, uma desativação feita agora mesmo pelo dono já aparece aqui (e não é desfeita por esta transação).
        Usuario usuario = usuarioRepository.travar(usuarioLogadoService.atual().id()).filter(Usuario::isAtivo)
                .orElseThrow(() -> new AcessoNegadoException("esta conta foi desativada"));
        loginTentativas.registrarTentativa(ip, usuario.getEmail());
        if (!SenhaValidator.cabeNoBcrypt(senha) || !passwordEncoder.matches(senha, usuario.getSenhaHash())) {
            throw new RegraNegocioException("senha incorreta");
        }
        loginTentativas.registrarSucesso(ip, usuario.getEmail());
        return usuario;
    }
}
