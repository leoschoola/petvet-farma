package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.CategoriaResponseDTO;
import br.com.petvetfarma.api.dto.PrecoResponseDTO;
import br.com.petvetfarma.api.dto.ProdutoRequestDTO;
import br.com.petvetfarma.api.dto.ProdutoResponseDTO;
import br.com.petvetfarma.api.exception.AcessoNegadoException;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ProdutoMapper;
import br.com.petvetfarma.api.model.Categoria;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.repository.CategoriaRepository;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.ProdutoImagemRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Produtos e categorias: o que a loja vende e por quanto. Quantidades ficam no EstoqueService. */
@Service
public class CatalogoService {

    private final ProdutoRepository produtoRepository;
    private final CategoriaRepository categoriaRepository;
    private final ProdutoImagemRepository imagemRepository;
    private final LoteRepository loteRepository;
    private final ProdutoMapper mapper;
    private final UsuarioLogadoService usuarioLogadoService;
    private final Clock relogio;

    public CatalogoService(ProdutoRepository produtoRepository, CategoriaRepository categoriaRepository,
                           ProdutoImagemRepository imagemRepository, LoteRepository loteRepository,
                           ProdutoMapper mapper, UsuarioLogadoService usuarioLogadoService, Clock relogio) {
        this.usuarioLogadoService = usuarioLogadoService;
        this.relogio = relogio;
        this.produtoRepository = produtoRepository;
        this.categoriaRepository = categoriaRepository;
        this.imagemRepository = imagemRepository;
        this.loteRepository = loteRepository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<CategoriaResponseDTO> listarCategorias() {
        return categoriaRepository.findAllByOrderByNomeAsc().stream().map(mapper::paraResponse).toList();
    }

    /**
     * Rota pública. Produto inativo só aparece para a equipe, e só se ela pedir.
     */
    @Transactional(readOnly = true)
    public List<ProdutoResponseDTO> buscar(String busca, Long categoriaId, boolean pedirInativos) {
        String termo = busca == null ? "" : busca.trim();
        boolean incluirInativos = pedirInativos && ehEquipe();
        List<Produto> produtos = produtoRepository.buscar(termo, categoriaId, !incluirInativos);
        return paraResponse(produtos);
    }

    /** Leitor de código de barras no balcão: um código, um produto. */
    @Transactional(readOnly = true)
    public ProdutoResponseDTO buscarPorCodigoBarras(String codigo) {
        Produto produto = produtoRepository.findByCodigoBarras(codigo.trim())
                .orElseThrow(() -> new RecursoNaoEncontradoException("nenhum produto com esse código de barras"));
        return paraResponse(List.of(produto)).getFirst();
    }

    @Transactional(readOnly = true)
    public ProdutoResponseDTO buscarPorId(Long id) {
        return paraResponse(List.of(buscarVisivel(id))).getFirst();
    }

    /**
     * Produto que quem chamou pode ver: inativo some para o público (404), como se não existisse.
     * Vale para todas as rotas públicas do produto (dados, preço e foto).
     */
    Produto buscarVisivel(Long id) {
        Produto produto = buscarEntidade(id);
        if (!produto.isAtivo() && !ehEquipe()) {
            throw new RecursoNaoEncontradoException("produto não encontrado");
        }
        return produto;
    }

    @Transactional
    public ProdutoResponseDTO cadastrar(ProdutoRequestDTO dto) {
        String codigo = normalizarCodigo(dto.codigoBarras());
        if (codigo != null && produtoRepository.existsByCodigoBarras(codigo)) {
            throw new ConflitoException("já existe um produto com esse código de barras");
        }
        Produto produto = new Produto(dto.nome().trim(), texto(dto.descricao()), buscarCategoria(dto.categoriaId()),
                codigo, dto.especie(), dto.tipoVenda(), dto.preco(), Boolean.TRUE.equals(dto.exigeReceita()),
                Boolean.TRUE.equals(dto.controlaValidade()), valorOuZero(dto.estoqueMinimo()));
        produto.definirControlado(controlado(dto, Boolean.TRUE.equals(dto.controlado())));
        return paraResponse(List.of(produtoRepository.save(produto))).getFirst();
    }

    @Transactional
    public ProdutoResponseDTO atualizar(Long id, ProdutoRequestDTO dto) {
        Produto produto = buscarEntidade(id);
        String codigo = normalizarCodigo(dto.codigoBarras());
        if (codigo != null && produtoRepository.existsByCodigoBarrasAndIdNot(codigo, id)) {
            throw new ConflitoException("já existe um produto com esse código de barras");
        }
        if (dto.tipoVenda() != produto.getTipoVenda()) {
            throw new RegraNegocioException("o tipo de venda não muda depois do cadastro, crie outro produto");
        }
        // Ausente no JSON = mantém como está. Vale para "ativo" e para "controlado".
        boolean controlado = dto.controlado() == null ? produto.isControlado() : dto.controlado();
        if (produto.isControlado() && !controlado && usuarioLogadoService.atual().perfil() != Perfil.DONO) {
            // Senão bastaria desmarcar, vender sem receita e marcar de novo.
            throw new AcessoNegadoException("só o dono pode tirar um remédio da lista de controlados");
        }
        boolean ativo = dto.ativo() == null ? produto.isAtivo() : dto.ativo();
        produto.atualizar(dto.nome().trim(), texto(dto.descricao()), buscarCategoria(dto.categoriaId()), codigo,
                dto.especie(), dto.preco(), Boolean.TRUE.equals(dto.exigeReceita()),
                Boolean.TRUE.equals(dto.controlaValidade()), valorOuZero(dto.estoqueMinimo()), ativo);
        produto.definirControlado(controlado(dto, controlado));
        // Sem save(): a entidade está "gerenciada" pela transação, e o Hibernate grava a mudança no commit.
        return paraResponse(List.of(produto)).getFirst();
    }

    /** Controlado (receita com notificação do MAPA) sempre exige receita. */
    private static boolean controlado(ProdutoRequestDTO dto, boolean controlado) {
        if (controlado && !Boolean.TRUE.equals(dto.exigeReceita())) {
            throw new RegraNegocioException("remédio controlado precisa estar marcado como \"exige receita\"");
        }
        return controlado;
    }

    @Transactional(readOnly = true)
    public PrecoResponseDTO calcularPreco(Long id, long quantidade) {
        if (quantidade <= 0) {
            throw new RegraNegocioException("a quantidade precisa ser maior que zero");
        }
        Produto produto = buscarVisivel(id);
        return new PrecoResponseDTO(produto.getId(), quantidade, produto.precoPara(quantidade));
    }

    private boolean ehEquipe() {
        return usuarioLogadoService.opcional().map(u -> u.perfil().ehEquipe()).orElse(false);
    }

    Produto buscarEntidade(Long id) {
        return produtoRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("produto não encontrado"));
    }

    /** Monta as respostas com 2 consultas no total (fotos e disponibilidade), seja 1 produto ou 100. */
    /** Também usado pelo "comprar de novo" do PedidoService (mesmo pacote). */
    List<ProdutoResponseDTO> paraResponse(List<Produto> produtos) {
        if (produtos.isEmpty()) {
            return List.of();
        }
        List<Long> ids = produtos.stream().map(Produto::getId).toList();
        Set<Long> comImagem = imagemRepository.idsComImagem(ids);
        Set<Long> disponiveis = loteRepository.idsDisponiveis(ids, LocalDate.now(relogio));
        boolean paraEquipe = ehEquipe();
        return produtos.stream()
                .map(p -> mapper.paraResponse(p, comImagem.contains(p.getId()), disponiveis.contains(p.getId()), paraEquipe))
                .toList();
    }

    private Categoria buscarCategoria(Long id) {
        return categoriaRepository.findById(id)
                .orElseThrow(() -> new RegraNegocioException("categoria não encontrada"));
    }

    private static String normalizarCodigo(String codigo) {
        return codigo == null || codigo.isBlank() ? null : codigo.trim();
    }

    private static String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private static long valorOuZero(Long valor) {
        return valor == null ? 0 : valor;
    }
}
