package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AbrirCaixaRequestDTO;
import br.com.petvetfarma.api.dto.CaixaResponseDTO;
import br.com.petvetfarma.api.dto.FecharCaixaRequestDTO;
import br.com.petvetfarma.api.dto.LancamentoCaixaRequestDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.VendaMapper;
import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.StatusCaixa;
import br.com.petvetfarma.api.model.TipoLancamentoCaixa;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.CaixaLancamentoRepository;
import br.com.petvetfarma.api.repository.CaixaRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.repository.PedidoRepository;
import br.com.petvetfarma.api.repository.VendaRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CaixaServiceTest {

    @Mock private CaixaRepository caixaRepository;
    @Mock private CaixaLancamentoRepository lancamentoRepository;
    @Mock private VendaRepository vendaRepository;
    @Mock private PedidoRepository pedidoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private UsuarioLogadoService usuarioLogadoService;

    private final Clock relogio = Clock.fixed(Instant.parse("2026-12-21T20:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private CaixaService service;
    private Caixa caixa;

    /** Resumo fake: R$ 120,00 em dinheiro neste caixa. */
    private record Resumo(FormaPagamento getForma, Long getQuantidade, BigDecimal getTotal, BigDecimal getTaxas)
            implements VendaRepository.ResumoPorForma {
    }

    @BeforeEach
    void criar() {
        service = new CaixaService(caixaRepository, lancamentoRepository, vendaRepository, pedidoRepository, usuarioRepository,
                usuarioLogadoService, new VendaMapper(), relogio);
        Usuario bruno = new Usuario("Bruno", "b@teste.dev", "x", Perfil.FUNCIONARIO, null);
        caixa = new Caixa(bruno, LocalDateTime.of(2026, 12, 21, 9, 0), new BigDecimal("100.00"));
        caixa.definirIdParaTeste(5L);
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(9L, Perfil.FUNCIONARIO));
        when(usuarioRepository.getReferenceById(9L)).thenReturn(bruno);
        when(caixaRepository.travarAberto()).thenReturn(Optional.of(caixa));
        when(vendaRepository.resumirPorForma(5L)).thenReturn(List.of(
                new Resumo(FormaPagamento.DINHEIRO, 2L, new BigDecimal("120.00"), BigDecimal.ZERO),
                new Resumo(FormaPagamento.CREDITO, 1L, new BigDecimal("80.00"), new BigDecimal("2.79"))));
        when(lancamentoRepository.somar(eq(5L), eq(TipoLancamentoCaixa.SUPRIMENTO))).thenReturn(new BigDecimal("20.00"));
        when(lancamentoRepository.somar(eq(5L), eq(TipoLancamentoCaixa.SANGRIA))).thenReturn(new BigDecimal("50.00"));
    }

    @Test
    void dinheiroEsperadoEAberturaMaisVendasEmDinheiroMaisSuprimentoMenosSangria() {
        // 100 + 120 + 20 − 50 = 190
        assertThat(service.dinheiroEsperado(caixa)).isEqualByComparingTo("190.00");
    }

    @Test
    void naoAbreSegundoCaixa() {
        when(caixaRepository.findByStatus(StatusCaixa.ABERTO)).thenReturn(Optional.of(caixa));
        assertThatThrownBy(() -> service.abrir(new AbrirCaixaRequestDTO(BigDecimal.TEN)))
                .isInstanceOf(ConflitoException.class)
                .hasMessage("já existe um caixa aberto");
    }

    @Test
    void sangriaNaoPassaDoDinheiroNaGaveta() {
        assertThatThrownBy(() -> service.lancar(new LancamentoCaixaRequestDTO(TipoLancamentoCaixa.SANGRIA,
                new BigDecimal("190.01"), "banco")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("sangria maior que o dinheiro no caixa: há R$ 190,00");
        verify(lancamentoRepository, never()).save(any());
    }

    @Test
    void caixaDeOntemPrecisaSerFechadoAntes() {
        Caixa deOntem = new Caixa(null, LocalDateTime.of(2026, 12, 20, 9, 0), BigDecimal.ZERO);
        when(caixaRepository.travarAberto()).thenReturn(Optional.of(deOntem));
        assertThatThrownBy(() -> service.travarCaixaDoDia())
                .hasMessage("o caixa de 20/12 ainda está aberto: feche-o antes de continuar");
    }

    @Test
    void fechamentoComDiferencaExigeJustificativa() {
        assertThatThrownBy(() -> service.fechar(new FecharCaixaRequestDTO(new BigDecimal("185.00"), " ")))
                .hasMessage("o dinheiro contado difere do esperado em -R$ 5,00: explique a diferença");

        CaixaResponseDTO fechado = service.fechar(new FecharCaixaRequestDTO(new BigDecimal("185.00"),
                "troco errado"));
        assertThat(fechado.status()).isEqualTo(StatusCaixa.FECHADO);
        assertThat(fechado.diferenca()).isEqualByComparingTo("-5.00");
        assertThat(fechado.taxas()).isNull();
    }

    @Test
    void donoVeTaxasELiquido() {
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(1L, Perfil.DONO));
        when(caixaRepository.findByStatus(StatusCaixa.ABERTO)).thenReturn(Optional.of(caixa));
        when(lancamentoRepository.findByCaixaIdOrderByCriadoEmAscIdAsc(anyLong())).thenReturn(List.of());

        CaixaResponseDTO atual = service.atual().orElseThrow();
        assertThat(atual.totalVendas()).isEqualByComparingTo("200.00");
        assertThat(atual.taxas()).isEqualByComparingTo("2.79");
        assertThat(atual.liquido()).isEqualByComparingTo("197.21");
        assertThat(atual.quantidadeVendas()).isEqualTo(3);
    }
}
