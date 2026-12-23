package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.EnderecoDTO;
import br.com.petvetfarma.api.exception.AcessoNegadoException;
import br.com.petvetfarma.api.mapper.ClienteMapper;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClienteServiceTest {

    @Mock private ClienteRepository clienteRepository;
    @Mock private UsuarioLogadoService usuarioLogadoService;
    private ClienteService service;

    @BeforeEach
    void criar() {
        service = new ClienteService(clienteRepository, new ClienteMapper(), usuarioLogadoService);
    }

    private Cliente clienteDoUsuario(long usuarioId) {
        Usuario u = new Usuario("Ana", "ana@x.com", "h", Perfil.CLIENTE, null);
        u.definirIdParaTeste(usuarioId);
        Cliente c = new Cliente("Ana", "12345678909", "11900000001", null,
                new ClienteMapper().paraEndereco(new EnderecoDTO("05815000", "Rua", "1", null, "B", "SP", "SP")));
        c.vincularUsuario(u);
        c.definirIdParaTeste(10L);
        return c;
    }

    @Test
    void buscaComMenosDeTresDigitosNemConsultaOBanco() {
        assertThat(service.buscar("12")).isEmpty();
        verifyNoInteractions(clienteRepository);
    }

    @Test
    void buscaComDigitosProcuraPeloComecoDoCpfSemFormatacao() {
        when(clienteRepository.findTop20ByCpfStartingWithOrderByNomeAsc("123456")).thenReturn(List.of());

        service.buscar("123.456");

        verify(clienteRepository).findTop20ByCpfStartingWithOrderByNomeAsc("123456");
    }

    @Test
    void buscaComLetrasProcuraPeloNome() {
        when(clienteRepository.findTop20ByAnonimizadoEmIsNullAndNomeContainingIgnoreCaseOrderByNomeAsc(anyString())).thenReturn(List.of());

        service.buscar("ana");

        verify(clienteRepository).findTop20ByAnonimizadoEmIsNullAndNomeContainingIgnoreCaseOrderByNomeAsc("ana");
    }

    @Test
    void clienteNaoAcessaOutroCliente() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(clienteDoUsuario(5L)));
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(99L, Perfil.CLIENTE));

        assertThatThrownBy(() -> service.buscarComPermissao(10L)).isInstanceOf(AcessoNegadoException.class);
    }

    @Test
    void clienteAcessaOProprioCadastro() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(clienteDoUsuario(5L)));
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(5L, Perfil.CLIENTE));

        assertThat(service.buscarComPermissao(10L).getId()).isEqualTo(10L);
    }

    @Test
    void equipeAcessaQualquerCliente() {
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(clienteDoUsuario(5L)));
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(1L, Perfil.FUNCIONARIO));

        assertThat(service.buscarComPermissao(10L).getId()).isEqualTo(10L);
    }

    @Test
    void cadastroAnonimizadoSomeDoCadastroMasContinuaAcessivelParaOProntuario() {
        Cliente c = clienteDoUsuario(5L);
        c.anonimizar(1L, java.time.LocalDateTime.now());
        when(clienteRepository.findById(10L)).thenReturn(Optional.of(c));
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(1L, Perfil.VETERINARIO));

        assertThat(service.buscarComPermissao(10L).getNome()).isEqualTo("Cadastro removido");
        assertThatThrownBy(() -> service.buscarAtivoComPermissao(10L))
                .isInstanceOf(br.com.petvetfarma.api.exception.RecursoNaoEncontradoException.class);
    }

    @Test
    void anonimizarApagaTudoQueIdentificaENaoRepete() {
        Cliente c = clienteDoUsuario(5L);
        c.definirConsentimentoWhatsapp(true);

        c.anonimizar(1L, java.time.LocalDateTime.now());

        assertThat(c.getCpf()).isNull();
        assertThat(c.getTelefone()).isNull();
        assertThat(c.getEmail()).isNull();
        assertThat(c.getEndereco()).isEqualTo(new Cliente.Endereco(null, null, null, null, null, null, null));
        assertThat(c.getUsuario()).isNull();
        assertThat(c.isConsentimentoWhatsapp()).isFalse();
        assertThatThrownBy(() -> c.anonimizar(1L, java.time.LocalDateTime.now()))
                .isInstanceOf(br.com.petvetfarma.api.exception.RegraNegocioException.class);
    }

    @Test
    void consentimentoGuardaADataERetirarApaga() {
        Cliente c = clienteDoUsuario(5L);

        c.definirConsentimentoWhatsapp(true);
        assertThat(c.getConsentimentoEm()).isNotNull();

        c.definirConsentimentoWhatsapp(false);
        assertThat(c.getConsentimentoEm()).isNull();
    }
}
