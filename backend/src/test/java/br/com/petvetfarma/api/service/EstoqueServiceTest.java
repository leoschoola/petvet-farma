package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.BaixaEstoqueRequestDTO;
import br.com.petvetfarma.api.dto.EntradaEstoqueRequestDTO;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ProdutoMapper;
import br.com.petvetfarma.api.model.Lote;
import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.model.TipoMovimentacao;
import br.com.petvetfarma.api.model.TipoVenda;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class EstoqueServiceTest {

    @Mock private ProdutoRepository produtoRepository;
    @Mock private LoteRepository loteRepository;
    @Mock private MovimentacaoEstoqueRepository movimentacaoRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private UsuarioLogadoService usuarioLogadoService;
    @Mock private CatalogoService catalogoService;

    private final Clock relogio = Clock.fixed(Instant.parse("2026-12-20T12:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final LocalDate hoje = LocalDate.of(2026, 12, 20);
    private EstoqueService service;
    private Produto remedio;

    @BeforeEach
    void criar() {
        service = new EstoqueService(produtoRepository, loteRepository, movimentacaoRepository, usuarioRepository,
                usuarioLogadoService, catalogoService, new ProdutoMapper(), relogio);
        remedio = new Produto("Antipulgas", null, null, null, null, TipoVenda.UNIDADE, new BigDecimal("89.90"),
                false, true, 0);
        remedio.definirIdParaTeste(1L);
        when(produtoRepository.buscarParaAtualizar(1L)).thenReturn(Optional.of(remedio));
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(9L, Perfil.FUNCIONARIO));
    }

    /** Cria um lote com saldo passando por uma movimentação, como no sistema de verdade. */
    private Lote lote(long id, String codigo, LocalDate validade, long saldo) {
        Lote lote = new Lote(remedio, codigo, validade);
        lote.definirIdParaTeste(id);
        new MovimentacaoEstoque(lote, TipoMovimentacao.ENTRADA, saldo, null, null, null, null);
        return lote;
    }

    @Test
    void baixaSemLoteSegueFefoEDivideEntreLotes() {
        Lote venceAntes = lote(10, "A", hoje.plusDays(10), 3);
        Lote venceDepois = lote(11, "B", hoje.plusDays(200), 10);
        // O repositório já devolve em ordem FEFO (ORDER BY validade); o service consome nessa ordem.
        when(loteRepository.lotesComSaldoEmOrdemFefo(1L)).thenReturn(List.of(venceAntes, venceDepois));

        service.registrarBaixa(new BaixaEstoqueRequestDTO(1L, 5L, TipoMovimentacao.PERDA, null, "caiu da prateleira"));

        ArgumentCaptor<MovimentacaoEstoque> captor = ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues()).extracting(m -> m.getLote().getCodigo(), MovimentacaoEstoque::getQuantidade)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("A", -3L), org.assertj.core.groups.Tuple.tuple("B", -2L));
        assertThat(venceAntes.getQuantidadeAtual()).isZero();
        assertThat(venceDepois.getQuantidadeAtual()).isEqualTo(8);
    }

    @Test
    void baixaMaiorQueOSaldoDa422ENaoMexeEmNada() {
        when(loteRepository.lotesComSaldoEmOrdemFefo(1L)).thenReturn(List.of(lote(10, "A", hoje.plusDays(10), 3)));

        assertThatThrownBy(() -> service.registrarBaixa(
                new BaixaEstoqueRequestDTO(1L, 4L, TipoMovimentacao.AJUSTE_NEGATIVO, null, "inventário")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("estoque insuficiente: há 3");
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void baixaNaoAceitaTipoDeEntrada() {
        assertThatThrownBy(() -> service.registrarBaixa(
                new BaixaEstoqueRequestDTO(1L, 1L, TipoMovimentacao.ENTRADA, null, "x")))
                .isInstanceOf(RegraNegocioException.class);
    }

    @Test
    void produtoQueControlaValidadeExigeLoteEValidadeNaEntrada() {
        assertThatThrownBy(() -> service.registrarEntrada(
                new EntradaEstoqueRequestDTO(1L, null, 5L, null, null, null, null)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("este produto controla validade: informe lote e validade");
    }

    @Test
    void entradaComValidadeVencidaDa422() {
        assertThatThrownBy(() -> service.registrarEntrada(
                new EntradaEstoqueRequestDTO(1L, null, 5L, "L1", hoje.minusDays(1), null, null)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("a validade já passou, confira a data");
    }

    @Test
    void mesmoLoteComOutraValidadeDa422() {
        when(loteRepository.findByProdutoIdAndCodigo(1L, "L1"))
                .thenReturn(Optional.of(lote(10, "L1", hoje.plusDays(30), 1)));

        assertThatThrownBy(() -> service.registrarEntrada(
                new EntradaEstoqueRequestDTO(1L, null, 5L, "l1", hoje.plusDays(60), null, null)))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("o lote L1 já existe com outra validade");
    }

    @Test
    void ajustePositivoPrecisaDeMotivo() {
        assertThatThrownBy(() -> service.registrarEntrada(
                new EntradaEstoqueRequestDTO(1L, TipoMovimentacao.AJUSTE_POSITIVO, 1L, "L1", hoje.plusDays(9), null, " ")))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("ajuste precisa de motivo");
    }
}
