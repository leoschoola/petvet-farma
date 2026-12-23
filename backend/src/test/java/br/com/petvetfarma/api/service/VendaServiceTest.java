package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.ItemVendaRequestDTO;
import br.com.petvetfarma.api.dto.VendaRequestDTO;
import br.com.petvetfarma.api.dto.VendaResponseDTO;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.VendaMapper;
import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.Lote;
import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.model.TipoDesconto;
import br.com.petvetfarma.api.model.TipoMovimentacao;
import br.com.petvetfarma.api.model.TipoVenda;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.model.Venda;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.repository.VendaRepository;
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
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class VendaServiceTest {

    @Mock private CaixaService caixaService;
    @Mock private TaxaCartaoService taxaCartaoService;
    @Mock private ProdutoRepository produtoRepository;
    @Mock private LoteRepository loteRepository;
    @Mock private MovimentacaoEstoqueRepository movimentacaoRepository;
    @Mock private VendaRepository vendaRepository;
    @Mock private ClienteRepository clienteRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private UsuarioLogadoService usuarioLogadoService;
    @Mock private br.com.petvetfarma.api.repository.PrescricaoItemRepository prescricaoRepository;

    private final Clock relogio = Clock.fixed(Instant.parse("2026-12-21T15:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final LocalDate hoje = LocalDate.of(2026, 12, 21);
    private VendaService service;
    private Produto racao;
    private Produto remedio;
    private Usuario vendedor;

    @BeforeEach
    void criar() {
        service = new VendaService(caixaService, taxaCartaoService, produtoRepository, loteRepository,
                movimentacaoRepository, vendaRepository, clienteRepository, usuarioRepository, usuarioLogadoService,
                new VendaMapper(), relogio, prescricaoRepository);
        vendedor = new Usuario("Bruno", "bruno@teste.dev", "x", Perfil.FUNCIONARIO, null);
        Caixa caixa = new Caixa(vendedor, LocalDateTime.of(2026, 12, 21, 9, 0), BigDecimal.ZERO);
        caixa.definirIdParaTeste(1L);
        when(caixaService.travarCaixaDoDia()).thenReturn(caixa);
        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(9L, Perfil.FUNCIONARIO));
        when(usuarioRepository.getReferenceById(9L)).thenReturn(vendedor);
        when(taxaCartaoService.percentualPara(any(), anyInt())).thenReturn(BigDecimal.ZERO);
        when(vendaRepository.save(any(Venda.class))).thenAnswer(inv -> {
            Venda v = inv.getArgument(0);
            v.definirIdParaTeste(77L);
            return v;
        });

        racao = new Produto("Ração a granel", null, null, null, null, TipoVenda.GRANEL, new BigDecimal("24.90"),
                false, false, 0);
        racao.definirIdParaTeste(2L);
        remedio = new Produto("Amoxicilina", null, null, null, null, TipoVenda.UNIDADE, new BigDecimal("46.00"),
                true, true, 0);
        remedio.definirIdParaTeste(7L);
    }

    private Lote lote(Produto p, long id, String codigo, LocalDate validade, long saldo) {
        Lote lote = new Lote(p, codigo, validade);
        lote.definirIdParaTeste(id);
        new MovimentacaoEstoque(lote, TipoMovimentacao.ENTRADA, saldo, null, null, null, null);
        return lote;
    }

    private static VendaRequestDTO pix(ItemVendaRequestDTO... itens) {
        return new VendaRequestDTO(null, List.of(itens), null, null, FormaPagamento.PIX, null, null);
    }

    @Test
    void vendaDeGranelCalculaPeloPesoEDaBaixaPorFefo() {
        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(racao));
        Lote primeiro = lote(racao, 1, "A", null, 200);
        Lote segundo = lote(racao, 2, "B", null, 1000);
        when(loteRepository.lotesVendaveisEmOrdemFefo(2L, hoje)).thenReturn(List.of(primeiro, segundo));

        VendaResponseDTO resposta = service.registrar(pix(new ItemVendaRequestDTO(2L, 350L, null, null)));

        assertThat(resposta.total()).isEqualByComparingTo("8.72");
        assertThat(primeiro.getQuantidadeAtual()).isZero();
        assertThat(segundo.getQuantidadeAtual()).isEqualTo(850);
        ArgumentCaptor<MovimentacaoEstoque> movs = ArgumentCaptor.forClass(MovimentacaoEstoque.class);
        verify(movimentacaoRepository, times(2)).save(movs.capture());
        assertThat(movs.getAllValues()).allSatisfy(m -> {
            assertThat(m.getTipo()).isEqualTo(TipoMovimentacao.VENDA);
            assertThat(m.getMotivo()).isEqualTo("venda #77");
        });
    }

    @Test
    void estoqueInsuficienteConsideraSoLotesNaValidadeENaoGravaNada() {
        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(racao));
        when(loteRepository.lotesVendaveisEmOrdemFefo(eq(2L), eq(hoje))).thenReturn(List.of(lote(racao, 1, "A", null, 300)));

        assertThatThrownBy(() -> service.registrar(pix(new ItemVendaRequestDTO(2L, 350L, null, null))))
                .isInstanceOf(RegraNegocioException.class)
                .hasMessage("estoque insuficiente de Ração a granel: há 300 g");
        verify(vendaRepository, never()).save(any());
    }

    @Test
    void produtoQueExigeReceitaPrecisaDaConferencia() {
        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(remedio));
        when(loteRepository.lotesVendaveisEmOrdemFefo(7L, hoje))
                .thenReturn(List.of(lote(remedio, 3, "AMX", hoje.plusDays(90), 5)));

        assertThatThrownBy(() -> service.registrar(pix(new ItemVendaRequestDTO(7L, 1L, false, null))))
                .hasMessage("o produto Amoxicilina exige receita: confira a receita antes de vender");

        VendaResponseDTO ok = service.registrar(pix(new ItemVendaRequestDTO(7L, 1L, true, null)));
        assertThat(ok.itens().getFirst().receitaConferida()).isTrue();
    }

    @Test
    void funcionarioDaAteDezPorCentoDeDescontoEODonoMais() {
        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(remedio));
        when(loteRepository.lotesVendaveisEmOrdemFefo(7L, hoje))
                .thenAnswer(inv -> List.of(lote(remedio, 3, "AMX", hoje.plusDays(90), 5)));
        VendaRequestDTO onzePorCento = new VendaRequestDTO(null, List.of(new ItemVendaRequestDTO(7L, 1L, true, null)),
                TipoDesconto.PERCENTUAL, new BigDecimal("11"), FormaPagamento.PIX, null, null);

        assertThatThrownBy(() -> service.registrar(onzePorCento)).hasMessage("desconto acima de 10% só com o dono");

        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(9L, Perfil.DONO));
        assertThat(service.registrar(onzePorCento).total()).isEqualByComparingTo("40.94");
    }

    @Test
    void mesmoProdutoDuasVezesEParcelasForaDoCreditoSaoRecusados() {
        assertThatThrownBy(() -> service.registrar(pix(new ItemVendaRequestDTO(2L, 100L, null, null),
                new ItemVendaRequestDTO(2L, 200L, null, null))))
                .hasMessage("o mesmo produto aparece duas vezes: junte as quantidades");

        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(racao));
        when(loteRepository.lotesVendaveisEmOrdemFefo(2L, hoje)).thenReturn(List.of(lote(racao, 1, "A", null, 1000)));
        VendaRequestDTO debito3x = new VendaRequestDTO(null, List.of(new ItemVendaRequestDTO(2L, 100L, null, null)),
                null, null, FormaPagamento.DEBITO, 3, null);
        assertThatThrownBy(() -> service.registrar(debito3x)).hasMessage("parcelas só no crédito");
    }

    @Test
    void taxaDoCartaoSoApareceParaODono() {
        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(racao));
        // Lote novo a cada chamada: as duas vendas do teste não dividem o mesmo saldo.
        when(loteRepository.lotesVendaveisEmOrdemFefo(2L, hoje))
                .thenAnswer(inv -> List.of(lote(racao, 1, "A", null, 5000)));
        when(taxaCartaoService.percentualPara(FormaPagamento.CREDITO, 2)).thenReturn(new BigDecimal("5.39"));
        VendaRequestDTO credito = new VendaRequestDTO(null, List.of(new ItemVendaRequestDTO(2L, 4000L, null, null)),
                null, null, FormaPagamento.CREDITO, 2, null);

        VendaResponseDTO doFuncionario = service.registrar(credito);
        assertThat(doFuncionario.taxaValor()).isNull();
        assertThat(doFuncionario.taxaPercentual()).isNull();

        when(usuarioLogadoService.atual()).thenReturn(new UsuarioLogado(9L, Perfil.DONO));
        VendaResponseDTO doDono = service.registrar(credito);
        // 99,60 × 5,39% = 5,36844 → 5,37
        assertThat(doDono.taxaValor()).isEqualByComparingTo("5.37");
    }

    @Test
    void produtoInativoNaoEVendido() {
        Produto inativo = new Produto("Coleira", null, null, null, null, TipoVenda.UNIDADE, new BigDecimal("29.90"),
                false, false, 0);
        inativo.definirIdParaTeste(8L);
        inativo.atualizar("Coleira", null, null, null, null, new BigDecimal("29.90"), false, false, 0, false);
        when(produtoRepository.travarEmOrdem(anyCollection())).thenReturn(List.of(inativo));

        assertThatThrownBy(() -> service.registrar(pix(new ItemVendaRequestDTO(8L, 1L, null, null))))
                .hasMessage("o produto Coleira está inativo");
    }
}
