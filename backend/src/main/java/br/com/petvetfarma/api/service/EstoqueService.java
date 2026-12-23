package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AlertaValidadeDTO;
import br.com.petvetfarma.api.dto.AlertasEstoqueDTO;
import br.com.petvetfarma.api.dto.BaixaEstoqueRequestDTO;
import br.com.petvetfarma.api.dto.EntradaEstoqueRequestDTO;
import br.com.petvetfarma.api.dto.EstoqueItemDTO;
import br.com.petvetfarma.api.dto.EstoqueProdutoDTO;
import br.com.petvetfarma.api.dto.MovimentacaoResponseDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ProdutoMapper;
import br.com.petvetfarma.api.model.Lote;
import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.model.TipoMovimentacao;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Estoque como livro-razão (decisão 0004). Toda mudança de saldo passa por aqui e vira uma
 * {@link MovimentacaoEstoque}. Nenhum outro lugar do sistema altera {@code lote.quantidade_atual}.
 */
@Service
public class EstoqueService {

    static final int MOVIMENTACOES_NO_DETALHE = 50;

    private final ProdutoRepository produtoRepository;
    private final LoteRepository loteRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final CatalogoService catalogoService;
    private final ProdutoMapper mapper;
    private final Clock relogio;

    public EstoqueService(ProdutoRepository produtoRepository, LoteRepository loteRepository,
                          MovimentacaoEstoqueRepository movimentacaoRepository, UsuarioRepository usuarioRepository,
                          UsuarioLogadoService usuarioLogadoService, CatalogoService catalogoService,
                          ProdutoMapper mapper, Clock relogio) {
        this.produtoRepository = produtoRepository;
        this.loteRepository = loteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.catalogoService = catalogoService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    /**
     * Entrada de mercadoria. Se o lote já existe (mesmo código), soma nele; a validade
     * precisa bater, senão é outro lote.
     */
    @Transactional
    public EstoqueProdutoDTO registrarEntrada(EntradaEstoqueRequestDTO dto) {
        Produto produto = travarProduto(dto.produtoId());
        if (!produto.isAtivo()) {
            throw new RegraNegocioException("produto inativo, reative antes de dar entrada");
        }
        TipoMovimentacao tipo = dto.tipo() == null ? TipoMovimentacao.ENTRADA : dto.tipo();
        if (tipo != TipoMovimentacao.ENTRADA && tipo != TipoMovimentacao.AJUSTE_POSITIVO) {
            throw new RegraNegocioException("entrada aceita só ENTRADA ou AJUSTE_POSITIVO");
        }
        if (tipo == TipoMovimentacao.AJUSTE_POSITIVO && texto(dto.motivo()) == null) {
            throw new RegraNegocioException("ajuste precisa de motivo");
        }
        Lote lote = loteDaEntrada(produto, dto.lote(), dto.validade(), tipo);
        movimentacaoRepository.save(new MovimentacaoEstoque(lote, tipo, dto.quantidade(), dto.custoUnitario(),
                texto(dto.motivo()), usuarioAtual(), agora()));
        return detalhar(produto);
    }

    /**
     * Baixa (ajuste negativo ou perda). Sem lote informado, segue FEFO: consome primeiro o lote que
     * vence antes, e pode gerar uma movimentação por lote tocado.
     */
    @Transactional
    public EstoqueProdutoDTO registrarBaixa(BaixaEstoqueRequestDTO dto) {
        // VENDA também é saída, mas só nasce de uma venda do balcão (com o id da venda).
        if (dto.tipo() != TipoMovimentacao.AJUSTE_NEGATIVO && dto.tipo() != TipoMovimentacao.PERDA) {
            throw new RegraNegocioException("baixa aceita só AJUSTE_NEGATIVO ou PERDA");
        }
        // A trava vem ANTES de ler o saldo. Quem chegar junto espera aqui e depois lê o saldo novo.
        Produto produto = travarProduto(dto.produtoId());
        Usuario usuario = usuarioAtual();
        LocalDateTime agora = agora();
        String motivo = dto.motivo().trim();

        if (dto.loteId() != null) {
            Lote lote = loteRepository.findById(dto.loteId())
                    .filter(l -> l.getProduto().getId().equals(produto.getId()))
                    .orElseThrow(() -> new RegraNegocioException("lote não encontrado neste produto"));
            if (lote.getQuantidadeAtual() < dto.quantidade()) {
                throw new RegraNegocioException("estoque insuficiente no lote " + lote.getCodigo()
                        + ": há " + lote.getQuantidadeAtual());
            }
            movimentacaoRepository.save(new MovimentacaoEstoque(lote, dto.tipo(), dto.quantidade(), null, motivo,
                    usuario, agora));
            return detalhar(produto);
        }

        List<Lote> lotes = loteRepository.lotesComSaldoEmOrdemFefo(produto.getId());
        long saldo = lotes.stream().mapToLong(Lote::getQuantidadeAtual).sum();
        if (saldo < dto.quantidade()) {
            throw new RegraNegocioException("estoque insuficiente: há " + saldo);
        }
        long falta = dto.quantidade();
        for (Lote lote : lotes) {
            if (falta == 0) {
                break;
            }
            long tirar = Math.min(falta, lote.getQuantidadeAtual());
            movimentacaoRepository.save(new MovimentacaoEstoque(lote, dto.tipo(), tirar, null, motivo, usuario, agora));
            falta -= tirar;
        }
        return detalhar(produto);
    }

    @Transactional(readOnly = true)
    public List<EstoqueItemDTO> listar(String busca, Long categoriaId) {
        List<Produto> produtos = produtoRepository.buscar(busca == null ? "" : busca.trim(), categoriaId, false);
        return paraItens(produtos);
    }

    @Transactional(readOnly = true)
    public EstoqueProdutoDTO detalhar(Long produtoId) {
        return detalhar(catalogoService.buscarEntidade(produtoId));
    }

    /**
     * Lotes vencidos ou vencendo em até {@code dias} dias, e produtos abaixo do estoque mínimo.
     */
    @Transactional(readOnly = true)
    public AlertasEstoqueDTO alertas(int dias) {
        if (dias < 0 || dias > 365) {
            throw new RegraNegocioException("dias deve estar entre 0 e 365");
        }
        LocalDate hoje = LocalDate.now(relogio);
        List<AlertaValidadeDTO> validade = loteRepository.vencendoAte(hoje.plusDays(dias)).stream()
                .map(l -> new AlertaValidadeDTO(l.getProduto().getId(), l.getProduto().getNome(),
                        l.getProduto().getTipoVenda(), l.getId(),
                        l.getCodigo(), l.getValidade(), ChronoUnit.DAYS.between(hoje, l.getValidade()),
                        l.getQuantidadeAtual()))
                .toList();
        List<EstoqueItemDTO> reposicao = listar("", null).stream()
                .filter(i -> i.ativo() && i.abaixoDoMinimo())
                .toList();
        return new AlertasEstoqueDTO(validade, reposicao);
    }

    private EstoqueProdutoDTO detalhar(Produto produto) {
        UsuarioLogado logado = usuarioLogadoService.atual();
        boolean mostrarCusto = logado.perfil() == Perfil.DONO;
        List<Lote> lotes = loteRepository.findByProdutoIdOrderByValidadeAscIdAsc(produto.getId());
        long saldo = lotes.stream().mapToLong(Lote::getQuantidadeAtual).sum();
        List<MovimentacaoResponseDTO> movimentacoes = movimentacaoRepository
                .findByProdutoIdOrderByCriadoEmDescIdDesc(produto.getId(), PageRequest.of(0, MOVIMENTACOES_NO_DETALHE))
                .stream().map(m -> mapper.paraResponse(m, mostrarCusto)).toList();
        return new EstoqueProdutoDTO(catalogoService.buscarPorId(produto.getId()), saldo,
                lotes.stream().filter(l -> l.getQuantidadeAtual() > 0).map(mapper::paraResponse).toList(),
                movimentacoes);
    }

    private List<EstoqueItemDTO> paraItens(List<Produto> produtos) {
        if (produtos.isEmpty()) {
            return List.of();
        }
        Map<Long, LoteRepository.ResumoEstoque> resumos = loteRepository
                .resumir(produtos.stream().map(Produto::getId).toList()).stream()
                .collect(Collectors.toMap(LoteRepository.ResumoEstoque::getProdutoId, Function.identity()));
        List<EstoqueItemDTO> itens = new ArrayList<>();
        for (Produto p : produtos) {
            LoteRepository.ResumoEstoque r = resumos.get(p.getId());
            long saldo = r == null || r.getSaldo() == null ? 0 : r.getSaldo();
            itens.add(new EstoqueItemDTO(p.getId(), p.getNome(), p.getCategoria().getNome(), p.getTipoVenda(), saldo,
                    p.getEstoqueMinimo(), saldo < p.getEstoqueMinimo(), r == null ? null : r.getProximaValidade(),
                    p.isAtivo()));
        }
        itens.sort(Comparator.comparing(EstoqueItemDTO::nome));
        return itens;
    }

    private Lote loteDaEntrada(Produto produto, String codigoInformado, LocalDate validade, TipoMovimentacao tipo) {
        String codigo = texto(codigoInformado);
        if (produto.isControlaValidade()) {
            if (codigo == null || validade == null) {
                throw new RegraNegocioException("este produto controla validade: informe lote e validade");
            }
        } else if (codigo == null) {
            codigo = Lote.SEM_LOTE;
            validade = null;
        }
        // Compra nova com validade passada é erro de digitação. Já o ajuste de contagem pode achar
        // unidades de um lote vencido: elas precisam entrar no livro para depois saírem como PERDA.
        if (tipo == TipoMovimentacao.ENTRADA && validade != null && validade.isBefore(LocalDate.now(relogio))) {
            throw new RegraNegocioException("a validade já passou, confira a data");
        }
        String codigoFinal = codigo.toUpperCase(Locale.ROOT);
        LocalDate validadeFinal = validade;
        return loteRepository.findByProdutoIdAndCodigo(produto.getId(), codigoFinal)
                .map(existente -> {
                    if (validadeFinal != null && !validadeFinal.equals(existente.getValidade())) {
                        throw new RegraNegocioException("o lote " + codigoFinal + " já existe com outra validade");
                    }
                    return existente;
                })
                .orElseGet(() -> loteRepository.save(new Lote(produto, codigoFinal, validadeFinal)));
    }

    private Produto travarProduto(Long produtoId) {
        return produtoRepository.buscarParaAtualizar(produtoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("produto não encontrado"));
    }

    private Usuario usuarioAtual() {
        return usuarioRepository.getReferenceById(usuarioLogadoService.atual().id());
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }
}
