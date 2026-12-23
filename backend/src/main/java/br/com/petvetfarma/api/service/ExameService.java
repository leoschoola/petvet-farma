package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.ConferirExameRequestDTO;
import br.com.petvetfarma.api.dto.ExameDonoDTO;
import br.com.petvetfarma.api.dto.ExameTipoDTO;
import br.com.petvetfarma.api.dto.MargemExamesDTO;
import br.com.petvetfarma.api.dto.MargemParceiroDTO;
import br.com.petvetfarma.api.dto.ParceiroDTO;
import br.com.petvetfarma.api.dto.ParceiroRequestDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClinicaMapper;
import br.com.petvetfarma.api.model.ParceiroExame;
import br.com.petvetfarma.api.model.PedidoExame;
import br.com.petvetfarma.api.model.StatusExame;
import br.com.petvetfarma.api.repository.ExameTipoRepository;
import br.com.petvetfarma.api.repository.ParceiroExameRepository;
import br.com.petvetfarma.api.repository.PedidoExameRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Exames terceirizados. A veterinária pede (no atendimento); o dono confere quem fez e quanto custou;
 * só exame conferido entra na margem. O dono vê dinheiro, não o conteúdo clínico (gap P7).
 */
@Service
public class ExameService {

    private final PedidoExameRepository pedidoExameRepository;
    private final ExameTipoRepository exameTipoRepository;
    private final ParceiroExameRepository parceiroRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final ClinicaMapper mapper;
    private final Clock relogio;

    public ExameService(PedidoExameRepository pedidoExameRepository, ExameTipoRepository exameTipoRepository,
                        ParceiroExameRepository parceiroRepository, UsuarioRepository usuarioRepository,
                        UsuarioLogadoService usuarioLogadoService, ClinicaMapper mapper, Clock relogio) {
        this.pedidoExameRepository = pedidoExameRepository;
        this.exameTipoRepository = exameTipoRepository;
        this.parceiroRepository = parceiroRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<ExameTipoDTO> tipos() {
        return exameTipoRepository.findByAtivoTrueOrderByNomeAsc().stream().map(mapper::paraExameTipo).toList();
    }

    @Transactional(readOnly = true)
    public List<ParceiroDTO> parceiros() {
        return parceiroRepository.findByAtivoTrueOrderByNomeAsc().stream().map(mapper::paraParceiro).toList();
    }

    @Transactional
    public ParceiroDTO cadastrarParceiro(ParceiroRequestDTO dto) {
        String nome = dto.nome().trim();
        if (parceiroRepository.existsByNomeIgnoreCase(nome)) {
            throw new ConflitoException("já existe um parceiro com esse nome");
        }
        String telefone = dto.telefone() == null || dto.telefone().isBlank() ? null : dto.telefone();
        return mapper.paraParceiro(parceiroRepository.save(new ParceiroExame(nome, telefone, LocalDateTime.now(relogio))));
    }

    @Transactional(readOnly = true)
    public List<ExameDonoDTO> listar(StatusExame status) {
        return pedidoExameRepository.listarPorStatus(status).stream().map(mapper::paraExameDono).toList();
    }

    /** Trava a linha: dois cliques em "conferir" não gravam dois custos (o segundo vê CONFERIDO e recebe 422). */
    @Transactional
    public ExameDonoDTO conferir(Long id, ConferirExameRequestDTO dto) {
        PedidoExame exame = pedidoExameRepository.travar(id)
                .filter(e -> !e.getAtendimento().isRascunho())
                .orElseThrow(() -> new RecursoNaoEncontradoException("exame não encontrado"));
        ParceiroExame parceiro = parceiroRepository.findById(dto.parceiroId()).filter(ParceiroExame::isAtivo)
                .orElseThrow(() -> new RegraNegocioException("parceiro não encontrado"));
        exame.conferir(parceiro, dto.custo(), usuarioRepository.getReferenceById(usuarioLogadoService.atual().id()),
                LocalDateTime.now(relogio));
        return mapper.paraExameDono(exame);
    }

    @Transactional(readOnly = true)
    public MargemExamesDTO margem(LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw new RegraNegocioException("a data final vem antes da inicial");
        }
        if (de.plusYears(1).isBefore(ate)) {
            throw new RegraNegocioException("escolha um período de até 1 ano");
        }
        List<PedidoExame> exames = pedidoExameRepository.conferidosEntre(de.atStartOfDay(), ate.plusDays(1).atStartOfDay());
        Map<String, BigDecimal[]> porParceiro = new TreeMap<>();
        BigDecimal cobrado = BigDecimal.ZERO;
        BigDecimal custo = BigDecimal.ZERO;
        for (PedidoExame e : exames) {
            cobrado = cobrado.add(e.getValorCobrado());
            custo = custo.add(e.getCusto());
            BigDecimal[] soma = porParceiro.computeIfAbsent(e.getParceiro().getNome(),
                    k -> new BigDecimal[] {BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO});
            soma[0] = soma[0].add(BigDecimal.ONE);
            soma[1] = soma[1].add(e.getValorCobrado());
            soma[2] = soma[2].add(e.getCusto());
        }
        List<MargemParceiroDTO> linhas = porParceiro.entrySet().stream()
                .map(en -> new MargemParceiroDTO(en.getKey(), en.getValue()[0].longValue(), en.getValue()[1],
                        en.getValue()[2], en.getValue()[1].subtract(en.getValue()[2])))
                .toList();
        return new MargemExamesDTO(de, ate, exames.size(), cobrado, custo, cobrado.subtract(custo), linhas);
    }
}
