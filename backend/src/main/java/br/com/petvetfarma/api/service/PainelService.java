package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.CaixaResponseDTO;
import br.com.petvetfarma.api.dto.PainelDTO;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.model.StatusMensagem;
import br.com.petvetfarma.api.repository.MensagemRepository;
import br.com.petvetfarma.api.repository.PainelRepository;
import br.com.petvetfarma.api.repository.VacinaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** Monta o painel do dono. Só lê: junta o que os outros services já sabem com os totais das views. */
@Service
public class PainelService {

    private static final int TOP_PRODUTOS = 5;
    /** Falha mais velha que isso não pede mais ação: o aviso do painel some sozinho. */
    private static final int DIAS_DE_FALHA = 7;

    private final PainelRepository repository;
    private final ExameService exameService;
    private final CaixaService caixaService;
    private final EstoqueService estoqueService;
    private final RetencaoService retencaoService;
    private final VacinaRepository vacinaRepository;
    private final MensagemRepository mensagemRepository;
    private final Clock relogio;

    public PainelService(PainelRepository repository, ExameService exameService, CaixaService caixaService,
                         EstoqueService estoqueService, RetencaoService retencaoService, VacinaRepository vacinaRepository,
                         MensagemRepository mensagemRepository, Clock relogio) {
        this.repository = repository;
        this.exameService = exameService;
        this.caixaService = caixaService;
        this.estoqueService = estoqueService;
        this.retencaoService = retencaoService;
        this.vacinaRepository = vacinaRepository;
        this.mensagemRepository = mensagemRepository;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public PainelDTO montar(LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw new RegraNegocioException("a data final vem antes da inicial");
        }
        if (de.plusYears(1).isBefore(ate)) {
            throw new RegraNegocioException("escolha um período de até 1 ano");
        }
        LocalDateTime inicio = de.atStartOfDay();
        LocalDateTime fim = ate.plusDays(1).atStartOfDay();
        long dias = ChronoUnit.DAYS.between(inicio, fim);
        PainelRepository.Total total = repository.total(inicio, fim);
        List<PainelRepository.Produto> produtos = repository.produtos(inicio, fim);

        return new PainelDTO(de, ate, total.vendas(), total.faturamento(), ticket(total), total.taxas(),
                total.faturamento().subtract(total.taxas()), repository.total(inicio.minusDays(dias), inicio).faturamento(),
                todosOsDias(de, ate, repository.porDia(inicio, fim)), repository.porOrigem(inicio, fim),
                produtos.stream().limit(TOP_PRODUTOS).map(PainelService::paraProduto).toList(),
                margem(produtos), exameService.margem(de, ate), agora());
    }

    private static BigDecimal ticket(PainelRepository.Total total) {
        return total.vendas() == 0 ? BigDecimal.ZERO
                : total.faturamento().divide(BigDecimal.valueOf(total.vendas()), 2, RoundingMode.HALF_UP);
    }

    /** O GROUP BY só devolve dias com venda; o gráfico precisa dos dias zerados também. */
    static List<PainelDTO.Dia> todosOsDias(LocalDate de, LocalDate ate, List<PainelDTO.Dia> comVenda) {
        Map<LocalDate, BigDecimal> porData = comVenda.stream()
                .collect(Collectors.toMap(PainelDTO.Dia::dia, PainelDTO.Dia::total));
        return de.datesUntil(ate.plusDays(1))
                .map(d -> new PainelDTO.Dia(d, porData.getOrDefault(d, BigDecimal.ZERO))).toList();
    }

    static PainelDTO.MargemProdutos margem(List<PainelRepository.Produto> produtos) {
        BigDecimal vendido = BigDecimal.ZERO;
        BigDecimal custo = BigDecimal.ZERO;
        long semCusto = 0;
        for (PainelRepository.Produto p : produtos) {
            if (p.custo() == null) {
                semCusto++; // contar como custo zero inflaria o lucro
            } else {
                vendido = vendido.add(p.total());
                custo = custo.add(p.custo());
            }
        }
        return new PainelDTO.MargemProdutos(vendido, custo, vendido.subtract(custo), semCusto);
    }

    private static PainelDTO.ProdutoVendido paraProduto(PainelRepository.Produto p) {
        return new PainelDTO.ProdutoVendido(p.produtoId(), p.nome(), p.tipoVenda(), p.quantidade(), p.total(), p.custo(),
                p.custo() == null ? null : p.total().subtract(p.custo()));
    }

    private PainelDTO.Agora agora() {
        LocalDate hoje = LocalDate.now(relogio);
        Optional<CaixaResponseDTO> caixa = caixaService.atual();
        return new PainelDTO.Agora(caixa.isPresent(), caixa.map(CaixaResponseDTO::dinheiroEsperado).orElse(null),
                repository.entregasEmAndamento(), repository.retiradasDe(hoje), estoqueService.alertas(0).reposicao(),
                vacinaRepository.proximasAte(hoje.plusDays(RetencaoService.DIAS_ANTES_DA_VACINA)).size(),
                retencaoService.contarSumidos(),
                mensagemRepository.countByStatusAndCriadoEmAfter(StatusMensagem.FALHOU, hoje.minusDays(DIAS_DE_FALHA).atStartOfDay()));
    }
}
