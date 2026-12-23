package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.ItemVendaRequestDTO;
import br.com.petvetfarma.api.dto.VendaRequestDTO;
import br.com.petvetfarma.api.dto.VendaResponseDTO;
import br.com.petvetfarma.api.dto.VendaResumoDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.VendaMapper;
import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.CalculoVenda;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.Lote;
import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.PrescricaoItem;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.model.StatusAtendimento;
import br.com.petvetfarma.api.model.TipoVenda;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.model.Venda;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.LoteRepository;
import br.com.petvetfarma.api.repository.MovimentacaoEstoqueRepository;
import br.com.petvetfarma.api.repository.PrescricaoItemRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.repository.VendaRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Venda do balcão (decisão 0005). Tudo numa transação só: ou a venda, os itens e as saídas de
 * estoque são gravados juntos, ou nada é gravado.
 */
@Service
public class VendaService {

    /** Funcionário dá até 10% de desconto; acima disso, só o dono. */
    static final BigDecimal LIMITE_DESCONTO_FUNCIONARIO = BigDecimal.TEN;

    private final CaixaService caixaService;
    private final TaxaCartaoService taxaCartaoService;
    private final ProdutoRepository produtoRepository;
    private final LoteRepository loteRepository;
    private final MovimentacaoEstoqueRepository movimentacaoRepository;
    private final VendaRepository vendaRepository;
    private final ClienteRepository clienteRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final VendaMapper mapper;
    private final Clock relogio;

    private final PrescricaoItemRepository prescricaoRepository;

    public VendaService(CaixaService caixaService, TaxaCartaoService taxaCartaoService,
                        ProdutoRepository produtoRepository, LoteRepository loteRepository,
                        MovimentacaoEstoqueRepository movimentacaoRepository, VendaRepository vendaRepository,
                        ClienteRepository clienteRepository, UsuarioRepository usuarioRepository,
                        UsuarioLogadoService usuarioLogadoService, VendaMapper mapper, Clock relogio,
                        PrescricaoItemRepository prescricaoRepository) {
        this.prescricaoRepository = prescricaoRepository;
        this.caixaService = caixaService;
        this.taxaCartaoService = taxaCartaoService;
        this.produtoRepository = produtoRepository;
        this.loteRepository = loteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.vendaRepository = vendaRepository;
        this.clienteRepository = clienteRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    @Transactional
    public VendaResponseDTO registrar(VendaRequestDTO dto) {
        UsuarioLogado logado = usuarioLogadoService.atual();

        // 1) Trava do caixa primeiro, depois dos produtos em ordem de id (ordem fixa = sem deadlock).
        Caixa caixa = caixaService.travarCaixaDoDia();
        Set<Long> ids = new HashSet<>();
        for (ItemVendaRequestDTO item : dto.itens()) {
            if (!ids.add(item.produtoId())) {
                throw new RegraNegocioException("o mesmo produto aparece duas vezes: junte as quantidades");
            }
        }
        Map<Long, Produto> produtos = produtoRepository.travarEmOrdem(ids).stream()
                .collect(Collectors.toMap(Produto::getId, Function.identity()));
        if (produtos.size() != ids.size()) {
            throw new RegraNegocioException("produto não encontrado");
        }

        // 2) Confere cada item e o estoque vendável (já com o saldo travado, ninguém muda no meio).
        LocalDate hoje = LocalDate.now(relogio);
        Map<Long, List<Lote>> lotesPorProduto = new HashMap<>();
        Map<Long, PrescricaoItem> receitas = new HashMap<>();
        List<BigDecimal> totais = new ArrayList<>();
        for (ItemVendaRequestDTO item : dto.itens()) {
            Produto p = produtos.get(item.produtoId());
            if (!p.isAtivo()) {
                throw new RegraNegocioException("o produto " + p.getNome() + " está inativo");
            }
            PrescricaoItem receita = conferirReceita(item, p, dto.clienteId());
            if (receita != null) {
                receitas.put(item.produtoId(), receita);
            } else if (p.isControlado()) {
                throw new RegraNegocioException("o produto " + p.getNome()
                        + " é controlado: só sai com a receita da veterinária no sistema");
            }
            if (receita == null && p.isExigeReceita() && !Boolean.TRUE.equals(item.receitaConferida())) {
                throw new RegraNegocioException("o produto " + p.getNome()
                        + " exige receita: confira a receita antes de vender");
            }
            BigDecimal total = p.precoPara(item.quantidade());
            if (total.signum() <= 0) {
                throw new RegraNegocioException("quantidade pequena demais de " + p.getNome());
            }
            List<Lote> lotes = loteRepository.lotesVendaveisEmOrdemFefo(p.getId(), hoje);
            long disponivel = lotes.stream().mapToLong(Lote::getQuantidadeAtual).sum();
            if (disponivel < item.quantidade()) {
                throw new RegraNegocioException("estoque insuficiente de " + p.getNome() + ": há "
                        + quantidadeLegivel(disponivel, p.getTipoVenda()));
            }
            lotesPorProduto.put(p.getId(), lotes);
            totais.add(total);
        }

        // 3) Pagamento e contas (classe pura, testada à parte).
        FormaPagamento forma = dto.formaPagamento();
        int parcelas = dto.parcelas() == null ? 1 : dto.parcelas();
        if (forma != FormaPagamento.CREDITO && parcelas != 1) {
            throw new RegraNegocioException("parcelas só no crédito");
        }
        BigDecimal taxaPercentual = taxaCartaoService.percentualPara(forma, parcelas);
        CalculoVenda.Resultado r = CalculoVenda.calcular(totais, dto.descontoTipo(), dto.descontoValor(), forma,
                dto.valorRecebido(), taxaPercentual);
        if (logado.perfil() != Perfil.DONO
                && CalculoVenda.passaDoLimite(r.subtotal(), r.desconto(), LIMITE_DESCONTO_FUNCIONARIO)) {
            throw new RegraNegocioException("desconto acima de 10% só com o dono");
        }

        Cliente cliente = dto.clienteId() == null ? null : clienteRepository.findById(dto.clienteId())
                .filter(c -> !c.isAnonimizado())
                .orElseThrow(() -> new RegraNegocioException("cliente não encontrado"));

        // 4) Grava a venda (o id sai do banco) e depois as saídas do estoque apontando para ela.
        Usuario vendedor = usuarioRepository.getReferenceById(logado.id());
        LocalDateTime agora = LocalDateTime.now(relogio);
        Venda venda = new Venda(caixa, cliente, vendedor, agora, r, forma, parcelas, taxaPercentual);
        for (int i = 0; i < dto.itens().size(); i++) {
            ItemVendaRequestDTO item = dto.itens().get(i);
            PrescricaoItem receita = receitas.get(item.produtoId());
            venda.adicionarItem(produtos.get(item.produtoId()), item.quantidade(), totais.get(i),
                    receita != null || Boolean.TRUE.equals(item.receitaConferida()), receita);
        }
        venda = vendaRepository.save(venda);

        for (ItemVendaRequestDTO item : dto.itens()) {
            long falta = item.quantidade();
            for (Lote lote : lotesPorProduto.get(item.produtoId())) {
                if (falta == 0) {
                    break;
                }
                long tirar = Math.min(falta, lote.getQuantidadeAtual());
                movimentacaoRepository.save(MovimentacaoEstoque.daVenda(lote, tirar, venda, vendedor, agora));
                falta -= tirar;
            }
        }
        return mapper.paraResponse(venda, logado.perfil() == Perfil.DONO);
    }

    @Transactional(readOnly = true)
    public VendaResponseDTO buscar(Long id) {
        Venda venda = vendaRepository.buscarCompleta(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("venda não encontrada"));
        return mapper.paraResponse(venda, usuarioLogadoService.atual().perfil() == Perfil.DONO);
    }

    @Transactional(readOnly = true)
    public List<VendaResumoDTO> listarDoCaixa(Long caixaId) {
        return vendaRepository.findByCaixaIdOrderByCriadoEmDescIdDesc(caixaId).stream().map(mapper::paraResumo).toList();
    }

    /**
     * Receita da veterinária no sistema (gap P7/P5). Confere se é deste produto, do tutor escolhido na venda,
     * se a quantidade cabe e se ainda não saiu em outra venda. O produto já está travado neste ponto, então
     * duas vendas da mesma receita fazem fila; o índice único no banco é a última barreira.
     */
    private PrescricaoItem conferirReceita(ItemVendaRequestDTO item, Produto p, Long clienteId) {
        if (item.prescricaoItemId() == null) {
            return null;
        }
        PrescricaoItem receita = prescricaoRepository.buscarCompleto(item.prescricaoItemId())
                .filter(r -> r.getAtendimento().getStatus() == StatusAtendimento.ASSINADO)
                .orElseThrow(() -> new RegraNegocioException("receita não encontrada"));
        if (!receita.getProduto().getId().equals(p.getId())) {
            throw new RegraNegocioException("a receita é de outro produto");
        }
        if (clienteId == null || !receita.getAtendimento().getPet().getCliente().getId().equals(clienteId)) {
            throw new RegraNegocioException("a receita é de outro cliente: escolha na venda o tutor do pet");
        }
        if (receita.getAtendimento().getAssinadoEm()
                .isBefore(LocalDateTime.now(relogio).minusDays(ReceitaService.DIAS_VALIDADE_NO_BALCAO))) {
            throw new RegraNegocioException("receita com mais de " + ReceitaService.DIAS_VALIDADE_NO_BALCAO
                    + " dias: o pet precisa passar pela veterinária de novo");
        }
        // O produto pode ter virado controlado depois da receita: sem o número da notificação, não sai.
        if (p.isControlado() && receita.getNumeroNotificacao() == null) {
            throw new RegraNegocioException("a receita não tem o número da notificação (MAPA): peça uma nova à veterinária");
        }
        if (item.quantidade() > receita.getQuantidade()) {
            throw new RegraNegocioException("a receita é de " + quantidadeLegivel(receita.getQuantidade(), p.getTipoVenda())
                    + ": não dá para vender mais que isso");
        }
        if (!prescricaoRepository.jaVendidas(List.of(receita.getId())).isEmpty()) {
            throw new ConflitoException("esta receita já saiu em outra venda");
        }
        return receita;
    }

    static String quantidadeLegivel(long quantidade, TipoVenda tipo) {
        return tipo == TipoVenda.GRANEL ? quantidade + " g" : quantidade + " un.";
    }
}
