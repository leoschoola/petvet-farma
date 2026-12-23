package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.MembroEquipeRequestDTO;
import br.com.petvetfarma.api.dto.UsuarioResponseDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.UsuarioMapper;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** O dono cadastra e desativa a equipe. Só o DONO chega aqui (@PreAuthorize no controller). */
@Service
public class EquipeService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final UsuarioMapper usuarioMapper;
    private final UsuarioLogadoService usuarioLogadoService;

    public EquipeService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                         UsuarioMapper usuarioMapper, UsuarioLogadoService usuarioLogadoService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.usuarioMapper = usuarioMapper;
        this.usuarioLogadoService = usuarioLogadoService;
    }

    @Transactional(readOnly = true)
    public List<UsuarioResponseDTO> listar() {
        return usuarioRepository.findByPerfilNotOrderByNomeAsc(Perfil.CLIENTE).stream()
                .map(usuario -> usuarioMapper.paraResponse(usuario, null))
                .toList();
    }

    @Transactional
    public UsuarioResponseDTO cadastrar(MembroEquipeRequestDTO dto) {
        if (dto.perfil() == Perfil.CLIENTE) {
            throw new RegraNegocioException("cliente se cadastra pelo app ou pelo balcão, não pela equipe");
        }
        String crmv = dto.crmv() == null || dto.crmv().isBlank() ? null : dto.crmv().trim();
        if (dto.perfil() == Perfil.VETERINARIO && crmv == null) {
            throw new RegraNegocioException("crmv é obrigatório para veterinário");
        }
        String email = AuthService.normalizarEmail(dto.email());
        if (usuarioRepository.existsByEmail(email)) {
            throw new ConflitoException("email já cadastrado");
        }
        Usuario usuario = new Usuario(dto.nome().trim(), email, passwordEncoder.encode(dto.senha()), dto.perfil(),
                dto.perfil() == Perfil.VETERINARIO ? crmv : null);
        return usuarioMapper.paraResponse(usuarioRepository.save(usuario), null);
    }

    @Transactional
    public UsuarioResponseDTO alterarAtivo(Long id, boolean ativo) {
        if (id.equals(usuarioLogadoService.atual().id())) {
            throw new RegraNegocioException("você não pode desativar a própria conta");
        }
        Usuario usuario = usuarioRepository.findById(id)
                .filter(u -> u.getPerfil().ehEquipe())
                .orElseThrow(() -> new RecursoNaoEncontradoException("membro da equipe não encontrado"));
        // Sem save(): a entidade está "gerenciada" pela transação, e o Hibernate grava
        // a mudança sozinho no commit (dirty checking).
        usuario.setAtivo(ativo);
        return usuarioMapper.paraResponse(usuario, null);
    }
}
