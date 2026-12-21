package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.CreditoDTO;
import br.com.petvetfarma.api.dto.EntregaCepDTO;
import br.com.petvetfarma.api.dto.ItemPedidoRequestDTO;
import br.com.petvetfarma.api.dto.PedidoRequestDTO;
import br.com.petvetfarma.api.dto.PedidoResponseDTO;
import br.com.petvetfarma.api.dto.PedidoResumoDTO;
import br.com.petvetfarma.api.dto.ProdutoResponseDTO;
import br.com.petvetfarma.api.dto.RecompraDTO;
import br.com.petvetfarma.api.dto.RetiradaRequestDTO;
import br.com.petvetfarma.api.exception.AcessoNegadoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.PedidoMapper;
import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.CalculoPedido;
import br.com.petvetfarma.api.model.CalculoVenda;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.CreditoCliente;
import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.Lote;
import br.com.petvetfarma.api.model.MetodoPagamentoOnline;
import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.model.StatusPedido;
import br.com.petvetfarma.api.model.TipoPedido;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.porta.AreaEntrega;
import br.com.petvetfarma.api.porta.GatewayPagamento;
import br.com.petvetfarma.api.porta.Notificador;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.CreditoClienteRepository;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import br.com.petvetfarma.api.repository.PedidoRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.repository.VendaRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Loja online (decisão 0006): pedido com entrega ou reserva com sinal, crédito na loja, status com
 * linha do tempo e avisos. Ordem fixa de travas: cliente → produtos (pedido novo), caixa → pedido
 * (retirada), pedido → produtos (cancelar/expirar). Produtos sempre por último e por id.
 */
@Service
public class PedidoService {

    private static final Logger log = LoggerFactory.getLogger(PedidoService.class);

    /** A reserva pode ser marcada para hoje até daqui a 7 dias. */
    static final int DIAS_MAX_RETIRADA = 7;
    private static final Set<StatusPedido> ATIVOS = Set.of(StatusPedido.RECEBIDO, StatusPedido.SEPARANDO,
            StatusPedido.SAIU_PARA_ENTREGA, StatusPedido.RESERVADO);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private final PedidoRepository pedidoRepository;
    private final ClienteRepository clienteRepository;
    private final ProdutoRepository produtoRepository;
    private final LoteRepository loteRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final CreditoClienteRepository creditoRepository;
    private final VendaRepository vendaRepository;
    private final UsuarioRepository usuarioRepository;
    private final CaixaService caixaService;
    private final TaxaCartaoService taxaCartaoService;
    private final CatalogoService catalogoService;
    private final GatewayPagamento gateway;
    private final Notificador notificador;
    private final AreaEntrega areaEntrega;
    private final UsuarioLogadoService usuarioLogadoService;
    private final PedidoMapper mapper;
    private final Clock relogio;

    public PedidoService(PedidoRepository pedidoRepository, ClienteRepository clienteRepository,
                         ProdutoRepository produtoRepository, LoteRepository loteRepository,
                         MovimentacaoEstoqueRepository movimentacaoRepository, CreditoClienteRepository creditoRepository,
                         VendaRepository vendaRepository, UsuarioRepository usuarioRepository, CaixaService caixaService,
                         TaxaCartaoService taxaCartaoService, CatalogoService catalogoService, GatewayPagamento gateway,
                         Notificador notificador, AreaEntrega areaEntrega, UsuarioLogadoService usuarioLogadoService,
                         PedidoMapper mapper, Clock relogio) {
        this.pedidoRepository = pedidoRepository;
        this.clienteRepository = clienteRepository;
        this.produtoRepository = produtoRepository;
        this.loteRepository = loteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.creditoRepository = creditoRepository;
        this.vendaRepository = vendaRepository;
        this.usuarioRepository = usuarioRepository;
        this.caixaService = caixaService;
        this.taxaCartaoService = taxaCartaoService;
        this.catalogoService = catalogoService;
        this.gateway = gateway;
        this.notificador = notificador;
        this.areaEntrega = areaEntrega;
        this.usuarioLogadoService = usuarioLogadoService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    // ------------------------------------------------------------------ cliente

    @Transactional
    public PedidoResponseDTO criar(PedidoRequestDTO dto) {
        UsuarioLogado logado = usuarioLogadoService.atual();
        LocalDate hoje = LocalDate.now(relogio);

        // 1) Regras que não dependem do banco travado.
        Set<Long> ids = new HashSet<>();
        for (ItemPedidoRequestDTO item : dto.itens()) {
            if (!ids.add(item.produtoId())) {
                throw new RegraNegocioException("o mesmo produto aparece duas vezes: junte as quantidades");
            }
        }
        if (dto.tipo() == TipoPedido.RETIRADA) {
            validarDataRetirada(dto.dataRetirada(), hoje);
        }

        // 2) Travas em ordem fixa: o cliente (saldo de crédito) e depois os produtos por id.
        Cliente cliente = clienteRepository.travarPorUsuario(logado.id())
                .orElseThrow(() -> new RegraNegocioException("complete seu cadastro antes de comprar"));
        String endereco = null;
        if (dto.tipo() == TipoPedido.ENTREGA) {
            Cliente.Endereco e = cliente.getEndereco();
            if (areaEntrega.regiaoAtendida(e.cep()).isEmpty()) {
                throw new RegraNegocioException("entregamos só até 3 km da loja: o CEP " + formatarCep(e.cep())
                        + " fica fora da área. Escolha retirar na loja");
            }
            endereco = e.logradouro() + ", " + e.numero() + (e.complemento() == null ? "" : " - " + e.complemento())
                    + " - " + e.bairro() + ", " + e.cidade() + "/" + e.uf() + " - CEP " + formatarCep(e.cep());
        }
        Map<Long, Produto> produtos = produtoRepository.travarEmOrdem(ids).stream()
                .collect(Collectors.toMap(Produto::getId, Function.identity()));
        if (produtos.size() != ids.size()) {
            throw new RegraNegocioException("produto não encontrado");
        }

        // 3) Cada item: ativo, sem receita, com estoque vendável (lotes dentro da validade).
        LocalDate validoAte = dto.tipo() == TipoPedido.RETIRADA ? dto.dataRetirada() : hoje;
        Map<Long, List<Lote>> lotesPorProduto = new HashMap<>();
        List<BigDecimal> totais = new ArrayList<>();
        for (ItemPedidoRequestDTO item : dto.itens()) {
            Produto p = produtos.get(item.produtoId());
            if (!p.isAtivo()) {
                throw new RegraNegocioException("o produto " + p.getNome() + " não está mais à venda");
            }
            if (p.isExigeReceita()) {
                throw new RegraNegocioException("o produto " + p.getNome()
                        + " exige receita: compre no balcão, com a receita em mãos");
            }
            BigDecimal total = p.precoPara(item.quantidade());
            if (total.signum() <= 0) {
                throw new RegraNegocioException("quantidade pequena demais de " + p.getNome());
            }
            // Reserva: o lote precisa estar na validade no dia da retirada, não só hoje.
            List<Lote> lotes = loteRepository.lotesVendaveisEmOrdemFefo(p.getId(), validoAte);
            long disponivel = lotes.stream().mapToLong(Lote::getQuantidadeAtual).sum();
            if (disponivel < item.quantidade()) {
                throw new RegraNegocioException("estoque insuficiente de " + p.getNome() + ": há "
                        + VendaService.quantidadeLegivel(disponivel, p.getTipoVenda()));
            }
            lotesPorProduto.put(p.getId(), lotes);
            totais.add(total);
        }

        // 4) Contas (classe pura) e cobrança. A cobrança vem por último: se for recusada, nada foi gravado.
        CalculoPedido.Resultado contas = CalculoPedido.calcular(totais, dto.tipo(),
                creditoRepository.saldo(cliente.getId()), Boolean.TRUE.equals(dto.usarCredito()));
        if (contas.devidoAgora().signum() <= 0) {
            // 20% de quase nada arredonda para R$ 0,00: sem sinal não há o que virar crédito depois.
            throw new RegraNegocioException("valor pequeno demais para reservar: aumente a quantidade");
        }
        MetodoPagamentoOnline metodo = null;
        GatewayPagamento.Cobranca cobranca = null;
        if (contas.pagarOnline().signum() > 0) {
            if (dto.pagamento() == null) {
                throw new RegraNegocioException("escolha como pagar: Pix ou cartão");
            }
            metodo = dto.pagamento().metodo();
            cobranca = gateway.cobrar(contas.pagarOnline(), metodo, Boolean.TRUE.equals(dto.pagamento().simularRecusa()),
                    "PetVet Farma - pedido online");
        }

        // 5) Grava. Se algo falhar depois da cobrança, devolve o dinheiro (compensação) e a transação desfaz o resto.
        try {
            Usuario usuario = cliente.getUsuario();
            LocalDateTime agora = LocalDateTime.now(relogio);
            Pedido pedido = new Pedido(cliente, dto.tipo(), contas,
                    dto.tipo() == TipoPedido.RETIRADA ? dto.dataRetirada() : null, endereco, metodo,
                    cobranca == null ? null : cobranca.id(), agora);
            for (int i = 0; i < dto.itens().size(); i++) {
                ItemPedidoRequestDTO item = dto.itens().get(i);
                pedido.adicionarItem(produtos.get(item.produtoId()), item.quantidade(), totais.get(i));
            }
            pedido = pedidoRepository.save(pedido);
            if (contas.creditoUsado().signum() > 0) {
                creditoRepository.save(new CreditoCliente(cliente, contas.creditoUsado().negate(),
                        "usado no pedido #" + pedido.getId(), pedido, agora));
            }
            for (ItemPedidoRequestDTO item : dto.itens()) {
                long falta = item.quantidade();
                for (Lote lote : lotesPorProduto.get(item.produtoId())) {
                    if (falta == 0) {
                        break;
                    }
                    long tirar = Math.min(falta, lote.getQuantidadeAtual());
                    movimentacaoRepository.save(MovimentacaoEstoque.doPedido(lote, tirar, pedido, false, usuario, agora));
                    falta -= tirar;
                }
            }
            notificador.notificar(usuario, dto.tipo() == TipoPedido.ENTREGA
                    ? "Recebemos seu pedido #" + pedido.getId() + ". Avisamos quando sair para entrega."
                    : "Reserva #" + pedido.getId() + " confirmada. Retire até " + pedido.getDataRetirada().format(DIA)
                    + " e pague o restante na loja.", pedido);
            // flush aqui dentro do try: um erro do banco (CHECK, FK) aparece agora, e não depois do return.
            pedidoRepository.flush();
            return mapper.paraResponse(pedido, false, false);
        } catch (RuntimeException e) {
            if (cobranca != null) {
                gateway.estornar(cobranca.id(), contas.pagarOnline());
            }
            throw e;
        }
    }

    @Transactional(readOnly = true)
    public List<PedidoResumoDTO> meus() {
        Cliente cliente = clienteDoLogado();
        return pedidoRepository.findByClienteIdOrderByCriadoEmDescIdDesc(cliente.getId()).stream()
                .map(mapper::paraResumo).toList();
    }

    @Transactional(readOnly = true)
    public PedidoResponseDTO buscar(Long id) {
        Pedido pedido = pedidoRepository.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("pedido não encontrado"));
        UsuarioLogado logado = usuarioLogadoService.atual();
        exigirPosseOuEquipe(pedido, logado);
        return paraResponse(pedido, logado);
    }

    @Transactional
    public PedidoResponseDTO cancelar(Long id) {
        UsuarioLogado logado = usuarioLogadoService.atual();
        Pedido pedido = pedidoRepository.travar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("pedido não encontrado"));
        exigirPosseOuEquipe(pedido, logado);
        encerrarDevolvendo(pedido, StatusPedido.CANCELADO, usuarioRepository.getReferenceById(logado.id()));
        return paraResponse(pedido, logado);
    }

    @Transactional(readOnly = true)
    public CreditoDTO credito() {
        Cliente cliente = clienteDoLogado();
        return new CreditoDTO(creditoRepository.saldo(cliente.getId()),
                creditoRepository.findByClienteIdOrderByCriadoEmDescIdDesc(cliente.getId()).stream()
                        .map(c -> new CreditoDTO.Lancamento(c.getValor(), c.getMotivo(),
                                c.getPedido() == null ? null : c.getPedido().getId(), c.getCriadoEm()))
                        .toList());
    }

    /** Produtos que o cliente já comprou (online ou no balcão), do mais recente para o mais antigo. */
    @Transactional(readOnly = true)
    public List<RecompraDTO> comprarDeNovo() {
        Cliente cliente = clienteDoLogado();
        Map<Long, PedidoRepository.Recompra> porProduto = new LinkedHashMap<>();
        Map<Long, Long> vezes = new HashMap<>();
        List<PedidoRepository.Recompra> todas = new ArrayList<>(pedidoRepository.recompraDosPedidos(cliente.getId()));
        todas.addAll(vendaRepository.recompraDoBalcao(cliente.getId()));
        for (PedidoRepository.Recompra r : todas) {
            vezes.merge(r.getProdutoId(), r.getVezes(), Long::sum);
            porProduto.merge(r.getProdutoId(), r, (a, b) -> a.getUltima().isAfter(b.getUltima()) ? a : b);
        }
        List<Produto> ativos = produtoRepository.findAllById(porProduto.keySet()).stream()
                .filter(Produto::isAtivo).toList();
        Map<Long, ProdutoResponseDTO> dtos = catalogoService.paraResponse(ativos).stream()
                .collect(Collectors.toMap(ProdutoResponseDTO::id, Function.identity()));
        return dtos.values().stream()
                .map(p -> new RecompraDTO(p, porProduto.get(p.id()).getUltima().toLocalDate(), vezes.get(p.id())))
                .sorted(Comparator.comparing(RecompraDTO::ultimaCompra).reversed()
                        .thenComparing(r -> r.produto().nome()))
                .limit(8)
                .toList();
    }

    // ------------------------------------------------------------------ equipe

    @Transactional(readOnly = true)
    public List<PedidoResumoDTO> listarParaEquipe(boolean soAtivos) {
        List<Pedido> pedidos = soAtivos ? pedidoRepository.findByStatusInOrderByCriadoEmAscIdAsc(ATIVOS)
                : pedidoRepository.findAllByOrderByCriadoEmDescIdDesc(PageRequest.of(0, 100));
        return pedidos.stream().map(mapper::paraResumo).toList();
    }

    /** O botão "avançar" da entrega: RECEBIDO → SEPARANDO → SAIU_PARA_ENTREGA → ENTREGUE. */
    @Transactional
    public PedidoResponseDTO avancar(Long id) {
        UsuarioLogado logado = usuarioLogadoService.atual();
        Pedido pedido = pedidoRepository.travar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("pedido não encontrado"));
        StatusPedido proximo = pedido.getStatus().proximoDaEntrega();
        if (proximo == null) {
            throw new RegraNegocioException(pedido.getTipo() == TipoPedido.RETIRADA
                    ? "reserva não avança por aqui: registre a retirada no balcão"
                    : "o pedido já está " + pedido.getStatus().getDescricao());
        }
        pedido.mudarStatus(proximo, usuarioRepository.getReferenceById(logado.id()), agora());
        notificador.notificar(pedido.getCliente().getUsuario(), switch (proximo) {
            case SEPARANDO -> "Pedido #" + pedido.getId() + ": estamos separando seus produtos.";
            case SAIU_PARA_ENTREGA -> "Pedido #" + pedido.getId() + " saiu para entrega.";
            default -> "Pedido #" + pedido.getId() + " entregue. Obrigado!";
        }, pedido);
        return paraResponse(pedido, logado);
    }

    /** Cliente chegou para retirar a reserva: paga o restante no caixa do dia. */
    @Transactional
    public PedidoResponseDTO registrarRetirada(Long id, RetiradaRequestDTO dto) {
        UsuarioLogado logado = usuarioLogadoService.atual();
        Caixa caixa = caixaService.travarCaixaDoDia(); // caixa primeiro, como na venda do balcão
        Pedido pedido = pedidoRepository.travar(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("pedido não encontrado"));
        if (pedido.getTipo() != TipoPedido.RETIRADA) {
            throw new RegraNegocioException("este pedido é de entrega, não de retirada");
        }
        LocalDate hoje = LocalDate.now(relogio);
        if (pedido.getStatus() == StatusPedido.RESERVADO && pedido.getDataRetirada().isBefore(hoje)) {
            throw new RegraNegocioException("a reserva venceu em " + pedido.getDataRetirada().format(DIA)
                    + ": o sinal virou crédito do cliente");
        }
        FormaPagamento forma = dto.formaPagamento();
        int parcelas = dto.parcelas() == null ? 1 : dto.parcelas();
        if (forma != FormaPagamento.CREDITO && parcelas != 1) {
            throw new RegraNegocioException("parcelas só no crédito");
        }
        BigDecimal taxa = taxaCartaoService.percentualPara(forma, parcelas);
        CalculoVenda.Resultado contas = CalculoVenda.calcular(List.of(pedido.getRestante()), null, null, forma,
                dto.valorRecebido(), taxa);
        pedido.registrarRetirada(caixa, usuarioRepository.getReferenceById(logado.id()), agora(), forma, parcelas,
                contas, taxa);
        notificador.notificar(pedido.getCliente().getUsuario(),
                "Reserva #" + pedido.getId() + " retirada. Obrigado pela visita!", pedido);
        return paraResponse(pedido, logado);
    }

    // ------------------------------------------------------------------ job

    @Transactional(readOnly = true)
    public List<Long> reservasVencidas() {
        return pedidoRepository.reservasVencidas(LocalDate.now(relogio));
    }

    /** Chamado pelo job, um pedido por transação: se um falhar, os outros seguem. */
    @Transactional
    public boolean expirar(Long id) {
        Pedido pedido = pedidoRepository.travar(id).orElse(null);
        if (pedido == null || pedido.getStatus() != StatusPedido.RESERVADO
                || !pedido.getDataRetirada().isBefore(LocalDate.now(relogio))) {
            return false; // alguém retirou ou cancelou entre a busca e a trava
        }
        encerrarDevolvendo(pedido, StatusPedido.EXPIRADO, null);
        return true;
    }

    // ------------------------------------------------------------------ apoio

    /**
     * Cancelamento e expiração: muda o status, devolve o estoque aos mesmos lotes e acerta o dinheiro.
     * Entrega cancelada: estorna o que foi pago online e devolve o crédito usado. Reserva cancelada ou
     * expirada: o sinal inteiro vira crédito na loja (regra combinada na decisão dos gaps).
     */
    private void encerrarDevolvendo(Pedido pedido, StatusPedido novo, Usuario quem) {
        LocalDateTime agora = agora();
        pedido.mudarStatus(novo, quem, agora);

        // Trava os produtos ANTES de ler os lotes: lido antes, o saldo do lote podia estar velho
        // (uma venda no balcão mudou no meio) e a devolução gravaria um número errado por cima.
        produtoRepository.travarEmOrdem(pedido.getItens().stream().map(i -> i.getProduto().getId()).collect(Collectors.toSet()));
        List<MovimentacaoEstoque> saidas = movimentacaoRepository.saidasDoPedido(pedido.getId());
        Usuario autor = quem != null ? quem : pedido.getCliente().getUsuario();
        for (MovimentacaoEstoque saida : saidas) {
            movimentacaoRepository.save(MovimentacaoEstoque.doPedido(saida.getLote(), -saida.getQuantidade(), pedido,
                    true, autor, agora));
        }

        Cliente cliente = pedido.getCliente();
        String aviso;
        if (pedido.getTipo() == TipoPedido.ENTREGA) {
            if (pedido.getPagoOnline().signum() > 0) {
                estornarDepoisDoCommit(pedido.getId(), pedido.getCobrancaId(), pedido.getPagoOnline());
            }
            if (pedido.getCreditoUsado().signum() > 0) {
                creditoRepository.save(new CreditoCliente(cliente, pedido.getCreditoUsado(),
                        "crédito devolvido do pedido #" + pedido.getId(), pedido, agora));
            }
            aviso = "Pedido #" + pedido.getId() + " cancelado. O valor pago volta pelo mesmo meio de pagamento.";
        } else {
            creditoRepository.save(new CreditoCliente(cliente, pedido.getSinal(),
                    "sinal da reserva #" + pedido.getId() + (novo == StatusPedido.EXPIRADO ? " (expirada)" : " (cancelada)"),
                    pedido, agora));
            aviso = "Reserva #" + pedido.getId() + (novo == StatusPedido.EXPIRADO ? " expirou" : " cancelada")
                    + ". O sinal de R$ " + pedido.getSinal().toPlainString().replace('.', ',')
                    + " virou crédito para a próxima compra.";
        }
        notificador.notificar(cliente.getUsuario(), aviso, pedido);
    }

    /**
     * O dinheiro só volta depois que o cancelamento está gravado de vez. Se o estorno fosse no meio da
     * transação e algo falhasse depois (rollback), o pedido voltaria a "recebido" com o dinheiro já
     * devolvido, e um segundo cancelamento estornaria de novo. Se o estorno falhar depois do commit,
     * o pedido segue cancelado e o log aponta a cobrança para acerto manual (num gateway real: fila com
     * nova tentativa). O log leva só ids, nada de dado pessoal.
     */
    private void estornarDepoisDoCommit(Long pedidoId, String cobrancaId, BigDecimal valor) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    gateway.estornar(cobrancaId, valor);
                } catch (RuntimeException e) {
                    log.error("estorno do pedido {} (cobrança {}) falhou: acertar manualmente", pedidoId, cobrancaId, e);
                }
            }
        });
    }

    private void validarDataRetirada(LocalDate data, LocalDate hoje) {
        if (data == null) {
            throw new RegraNegocioException("escolha o dia da retirada");
        }
        LocalDate limite = hoje.plusDays(DIAS_MAX_RETIRADA);
        if (data.isBefore(hoje) || data.isAfter(limite)) {
            throw new RegraNegocioException("a retirada vai de hoje até " + limite.format(DIA));
        }
        if (data.getDayOfWeek() == DayOfWeek.SUNDAY) {
            throw new RegraNegocioException("a loja não abre aos domingos: escolha outro dia");
        }
    }

    private void exigirPosseOuEquipe(Pedido pedido, UsuarioLogado logado) {
        if (logado.perfil() == Perfil.DONO || logado.perfil() == Perfil.FUNCIONARIO) {
            return;
        }
        Usuario dono = pedido.getCliente().getUsuario();
        if (logado.perfil() != Perfil.CLIENTE || dono == null || !dono.getId().equals(logado.id())) {
            throw new AcessoNegadoException("este pedido não é seu");
        }
    }

    private PedidoResponseDTO paraResponse(Pedido pedido, UsuarioLogado logado) {
        boolean equipe = logado.perfil() == Perfil.DONO || logado.perfil() == Perfil.FUNCIONARIO;
        return mapper.paraResponse(pedido, equipe, logado.perfil() == Perfil.DONO);
    }

    private Cliente clienteDoLogado() {
        return clienteRepository.findByUsuarioId(usuarioLogadoService.atual().id())
                .orElseThrow(() -> new RegraNegocioException("complete seu cadastro antes de comprar"));
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }

    static String formatarCep(String cep) {
        String d = cep.replaceAll("\\D", "");
        return d.length() == 8 ? d.substring(0, 5) + "-" + d.substring(5) : cep;
    }

    /** Pública: "entregam no meu CEP?" (vitrine e carrinho). */
    public EntregaCepDTO consultarCep(String cep) {
        String digitos = cep.replaceAll("\\D", "");
        if (digitos.length() != 8) {
            throw new RegraNegocioException("CEP precisa ter 8 dígitos");
        }
        return areaEntrega.regiaoAtendida(digitos)
                .map(regiao -> new EntregaCepDTO(formatarCep(digitos), true, regiao, CalculoPedido.FRETE))
                .orElseGet(() -> new EntregaCepDTO(formatarCep(digitos), false, null, null));
    }
}
