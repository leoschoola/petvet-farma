package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AbrirCaixaRequestDTO;
import br.com.petvetfarma.api.dto.CaixaResponseDTO;
import br.com.petvetfarma.api.dto.CaixaResumoDTO;
import br.com.petvetfarma.api.dto.FecharCaixaRequestDTO;
import br.com.petvetfarma.api.dto.LancamentoCaixaRequestDTO;
import br.com.petvetfarma.api.dto.ResumoFormaDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.VendaMapper;
import br.com.petvetfarma.api.model.Caixa;
import br.com.petvetfarma.api.model.CaixaLancamento;
import br.com.petvetfarma.api.model.FormaPagamento;
import br.com.petvetfarma.api.model.Moeda;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.StatusCaixa;
import br.com.petvetfarma.api.model.TipoLancamentoCaixa;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.repository.CaixaLancamentoRepository;
import br.com.petvetfarma.api.repository.CaixaRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.repository.PedidoRepository;
import br.com.petvetfarma.api.repository.VendaRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Caixa diário (decisão 0005): abertura com fundo de troco, sangria e suprimento, fechamento com
 * a contagem. O dinheiro esperado na gaveta é calculado a partir dos registros, nunca digitado.
 */
@Service
public class CaixaService {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");
    static final int HISTORICO = 60;

    private final CaixaRepository caixaRepository;
    private final CaixaLancamentoRepository lancamentoRepository;
    private final VendaRepository vendaRepository;
    private final PedidoRepository pedidoRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final VendaMapper mapper;
    private final Clock relogio;

    public CaixaService(CaixaRepository caixaRepository, CaixaLancamentoRepository lancamentoRepository,
                        VendaRepository vendaRepository, PedidoRepository pedidoRepository, UsuarioRepository usuarioRepository,
                        UsuarioLogadoService usuarioLogadoService, VendaMapper mapper, Clock relogio) {
        this.caixaRepository = caixaRepository;
        this.lancamentoRepository = lancamentoRepository;
        this.vendaRepository = vendaRepository;
        this.pedidoRepository = pedidoRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public Optional<CaixaResponseDTO> atual() {
        return caixaRepository.findByStatus(StatusCaixa.ABERTO).map(this::paraResponse);
    }

    @Transactional
    public CaixaResponseDTO abrir(AbrirCaixaRequestDTO dto) {
        if (caixaRepository.findByStatus(StatusCaixa.ABERTO).isPresent()) {
            // Se duas pessoas abrirem juntas, o índice único parcial do banco barra a segunda (409 também).
            throw new ConflitoException("já existe um caixa aberto");
        }
        Caixa caixa = caixaRepository.save(new Caixa(usuarioAtual(), agora(), Moeda.arredondar(dto.valorAbertura())));
        return paraResponse(caixa);
    }

    @Transactional
    public CaixaResponseDTO lancar(LancamentoCaixaRequestDTO dto) {
        Caixa caixa = travarCaixaDoDia();
        BigDecimal valor = Moeda.arredondar(dto.valor());
        if (dto.tipo() == TipoLancamentoCaixa.SANGRIA) {
            BigDecimal naGaveta = dinheiroEsperado(caixa);
            if (valor.compareTo(naGaveta) > 0) {
                throw new RegraNegocioException("sangria maior que o dinheiro no caixa: há " + Moeda.formatar(naGaveta));
            }
        }
        lancamentoRepository.save(new CaixaLancamento(caixa, dto.tipo(), valor, dto.motivo().trim(), usuarioAtual(),
                agora()));
        return paraResponse(caixa);
    }

    @Transactional
    public CaixaResponseDTO fechar(FecharCaixaRequestDTO dto) {
        Caixa caixa = caixaRepository.travarAberto()
                .orElseThrow(() -> new RegraNegocioException("nenhum caixa aberto"));
        BigDecimal esperado = dinheiroEsperado(caixa);
        BigDecimal contado = Moeda.arredondar(dto.valorContado());
        BigDecimal diferenca = contado.subtract(esperado);
        String justificativa = dto.justificativa() == null || dto.justificativa().isBlank()
                ? null : dto.justificativa().trim();
        if (diferenca.signum() != 0 && justificativa == null) {
            throw new RegraNegocioException("o dinheiro contado difere do esperado em " + Moeda.formatar(diferenca)
                    + ": explique a diferença");
        }
        caixa.fechar(usuarioAtual(), agora(), esperado, contado, justificativa);
        return paraResponse(caixa);
    }

    @Transactional(readOnly = true)
    public CaixaResponseDTO buscar(Long id) {
        return caixaRepository.findById(id).map(this::paraResponse)
                .orElseThrow(() -> new RecursoNaoEncontradoException("caixa não encontrado"));
    }

    @Transactional(readOnly = true)
    public List<CaixaResumoDTO> historico() {
        return caixaRepository.findAllByOrderByAbertoEmDesc(PageRequest.of(0, HISTORICO)).stream()
                .map(mapper::paraResumo).toList();
    }

    /**
     * Caixa aberto hoje, travado até o fim da transação. Venda e lançamento passam por aqui primeiro
     * (a trava do caixa vem antes da trava dos produtos: ordem fixa evita deadlock).
     */
    Caixa travarCaixaDoDia() {
        Caixa caixa = caixaRepository.travarAberto()
                .orElseThrow(() -> new RegraNegocioException("nenhum caixa aberto: abra o caixa primeiro"));
        if (!caixa.getAbertoEm().toLocalDate().equals(LocalDate.now(relogio))) {
            throw new RegraNegocioException("o caixa de " + caixa.getAbertoEm().format(DIA)
                    + " ainda está aberto: feche-o antes de continuar");
        }
        return caixa;
    }

    /** Abertura + recebimentos em dinheiro (vendas e retiradas de reserva) + suprimentos − sangrias. */
    BigDecimal dinheiroEsperado(Caixa caixa) {
        BigDecimal dinheiro = resumoDoCaixa(caixa.getId()).stream()
                .filter(r -> r.forma() == FormaPagamento.DINHEIRO)
                .map(Recebido::total)
                .findFirst().orElse(BigDecimal.ZERO);
        return Moeda.arredondar(caixa.getValorAbertura()
                .add(dinheiro)
                .add(lancamentoRepository.somar(caixa.getId(), TipoLancamentoCaixa.SUPRIMENTO))
                .subtract(lancamentoRepository.somar(caixa.getId(), TipoLancamentoCaixa.SANGRIA)));
    }

    /** O que entrou no caixa por forma: vendas do balcão somadas às retiradas de reserva (fase 4). */
    List<Recebido> resumoDoCaixa(Long caixaId) {
        Map<FormaPagamento, Recebido> porForma = new EnumMap<>(FormaPagamento.class);
        List<VendaRepository.ResumoPorForma> linhas = new ArrayList<>(vendaRepository.resumirPorForma(caixaId));
        linhas.addAll(pedidoRepository.resumirRetiradasPorForma(caixaId));
        for (VendaRepository.ResumoPorForma r : linhas) {
            Recebido novo = new Recebido(r.getForma(), r.getQuantidade(), nulo(r.getTotal()), nulo(r.getTaxas()));
            porForma.merge(r.getForma(), novo, (a, b) -> new Recebido(a.forma(), a.quantidade() + b.quantidade(),
                    a.total().add(b.total()), a.taxas().add(b.taxas())));
        }
        return List.copyOf(porForma.values());
    }

    record Recebido(FormaPagamento forma, long quantidade, BigDecimal total, BigDecimal taxas) {
    }

    private static BigDecimal nulo(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    private CaixaResponseDTO paraResponse(Caixa caixa) {
        boolean dono = usuarioLogadoService.atual().perfil() == Perfil.DONO;
        List<Recebido> resumo = resumoDoCaixa(caixa.getId());
        List<ResumoFormaDTO> porForma = resumo.stream()
                .map(r -> new ResumoFormaDTO(r.forma(), r.quantidade(), Moeda.arredondar(r.total()),
                        dono ? Moeda.arredondar(r.taxas()) : null))
                .toList();
        long quantidade = resumo.stream().mapToLong(Recebido::quantidade).sum();
        BigDecimal total = Moeda.arredondar(resumo.stream().map(Recebido::total).reduce(BigDecimal.ZERO, BigDecimal::add));
        BigDecimal taxas = Moeda.arredondar(resumo.stream().map(Recebido::taxas).reduce(BigDecimal.ZERO, BigDecimal::add));
        return new CaixaResponseDTO(caixa.getId(), caixa.getStatus(), caixa.getAbertoPor().getNome(),
                caixa.getAbertoEm(), caixa.getValorAbertura(), quantidade, total, porForma,
                Moeda.arredondar(lancamentoRepository.somar(caixa.getId(), TipoLancamentoCaixa.SUPRIMENTO)),
                Moeda.arredondar(lancamentoRepository.somar(caixa.getId(), TipoLancamentoCaixa.SANGRIA)),
                caixa.isAberto() ? dinheiroEsperado(caixa) : caixa.getValorEsperado(),
                dono ? taxas : null, dono ? total.subtract(taxas) : null,
                lancamentoRepository.findByCaixaIdOrderByCriadoEmAscIdAsc(caixa.getId()).stream()
                        .map(mapper::paraResponse).toList(),
                caixa.getFechadoPor() == null ? null : caixa.getFechadoPor().getNome(), caixa.getFechadoEm(),
                caixa.getValorContado(), caixa.getDiferenca(), caixa.getJustificativa());
    }

    private Usuario usuarioAtual() {
        return usuarioRepository.getReferenceById(usuarioLogadoService.atual().id());
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
