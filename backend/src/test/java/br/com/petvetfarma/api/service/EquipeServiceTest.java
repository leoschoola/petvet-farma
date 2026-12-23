package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.MembroEquipeRequestDTO;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.UsuarioMapper;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EquipeServiceTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private UsuarioLogadoService usuarioLogadoService;
    private EquipeService service;

    @BeforeEach
    void criar() {
        service = new EquipeService(usuarioRepository, new BCryptPasswordEncoder(4), new UsuarioMapper(),
                usuarioLogadoService);
    }

    @Test
    void veterinarioSemCrmvNaoPodeSerCadastrado() {
        var dto = new MembroEquipeRequestDTO("Paula", "paula@x.com", "12345678", Perfil.VETERINARIO, " ");

        assertThatThrownBy(() -> service.cadastrar(dto))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("crmv é obrigatório para veterinário");
    }

    @Test
    void equipeNaoCadastraCliente() {
        var dto = new MembroEquipeRequestDTO("Ana", "ana@x.com", "12345678", Perfil.CLIENTE, null);

        assertThatThrownBy(() -> service.cadastrar(dto)).isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void donoNaoDesativaAPropriaConta() {
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(1L, Perfil.DONO));

        assertThatThrownBy(() -> service.alterarAtivo(1L, false))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("você não pode desativar a própria conta");
    }
}
