package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AdendoRequestDTO;
import br.com.petvetfarma.api.dto.AtendimentoDTO;
import br.com.petvetfarma.api.dto.AtendimentoRequestDTO;
import br.com.petvetfarma.api.dto.AtendimentoResumoDTO;
import br.com.petvetfarma.api.dto.ExamePedidoRequestDTO;
import br.com.petvetfarma.api.dto.FichaClinicaDTO;
import br.com.petvetfarma.api.dto.FichaClinicaRequestDTO;
import br.com.petvetfarma.api.dto.FichaPetDTO;
import br.com.petvetfarma.api.dto.NovoAtendimentoRequestDTO;
import br.com.petvetfarma.api.dto.PetClinicaDTO;
import br.com.petvetfarma.api.dto.PrescricaoRequestDTO;
import br.com.petvetfarma.api.exception.AcessoNegadoException;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClinicaMapper;
import br.com.petvetfarma.api.model.Adendo;
import br.com.petvetfarma.api.model.Atendimento;
import br.com.petvetfarma.api.model.ExameTipo;
import br.com.petvetfarma.api.model.FichaClinica;
import br.com.petvetfarma.api.model.ParceiroExame;
import br.com.petvetfarma.api.model.PedidoExame;
import br.com.petvetfarma.api.model.Perfil;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.PrescricaoItem;
import br.com.petvetfarma.api.model.Produto;
import br.com.petvetfarma.api.model.StatusAtendimento;
import br.com.petvetfarma.api.model.StatusTermo;
import br.com.petvetfarma.api.model.TermoConsentimento;
import br.com.petvetfarma.api.model.TipoTermo;
import br.com.petvetfarma.api.model.Usuario;
import br.com.petvetfarma.api.pdf.DocumentoPdf;
import br.com.petvetfarma.api.pdf.GeradorPdf;
import br.com.petvetfarma.api.repository.AdendoRepository;
import br.com.petvetfarma.api.repository.AtendimentoRepository;
import br.com.petvetfarma.api.repository.ExameTipoRepository;
import br.com.petvetfarma.api.repository.FichaClinicaRepository;
import br.com.petvetfarma.api.repository.ParceiroExameRepository;
import br.com.petvetfarma.api.repository.PetRepository;
import br.com.petvetfarma.api.repository.ProdutoRepository;
import br.com.petvetfarma.api.repository.TermoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogado;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Prontuário: ficha do pet, atendimentos SOAP (rascunho → assinado → adendo), receita e pedidos de exame.
 * Quem vê o quê (gap P7): a veterinária vê tudo; o tutor vê o que foi ASSINADO do próprio pet;
 * balcão e dono não leem o conteúdo clínico (o @PreAuthorize do controller já barra).
 */
@Service
public class ClinicaService {

    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final PetRepository petRepository;
    private final AtendimentoRepository atendimentoRepository;
    private final AdendoRepository adendoRepository;
    private final FichaClinicaRepository fichaRepository;
    private final CarteiraDeVacinas carteiraDeVacinas;
    private final TermoRepository termoRepository;
    private final ProdutoRepository produtoRepository;
    private final ExameTipoRepository exameTipoRepository;
    private final ParceiroExameRepository parceiroRepository;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final ClienteService clienteService;
    private final ClinicaMapper mapper;
    private final GeradorPdf geradorPdf;
    private final Clock relogio;

    public ClinicaService(PetRepository petRepository, AtendimentoRepository atendimentoRepository,
                          AdendoRepository adendoRepository, FichaClinicaRepository fichaRepository,
                          CarteiraDeVacinas carteiraDeVacinas, TermoRepository termoRepository,
                          ProdutoRepository produtoRepository, ExameTipoRepository exameTipoRepository,
                          ParceiroExameRepository parceiroRepository, UsuarioRepository usuarioRepository,
                          UsuarioLogadoService usuarioLogadoService, ClienteService clienteService,
                          ClinicaMapper mapper, GeradorPdf geradorPdf, Clock relogio) {
        this.petRepository = petRepository;
        this.atendimentoRepository = atendimentoRepository;
        this.adendoRepository = adendoRepository;
        this.fichaRepository = fichaRepository;
        this.carteiraDeVacinas = carteiraDeVacinas;
        this.termoRepository = termoRepository;
        this.produtoRepository = produtoRepository;
        this.exameTipoRepository = exameTipoRepository;
        this.parceiroRepository = parceiroRepository;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.clienteService = clienteService;
        this.mapper = mapper;
        this.geradorPdf = geradorPdf;
        this.relogio = relogio;
    }

    // ------------------------------------------------------------------ ficha

    @Transactional(readOnly = true)
    public List<PetClinicaDTO> buscarPets(String busca) {
        String termo = busca == null ? "" : busca.trim();
        String cpf = termo.replaceAll("\\D", "");
        return petRepository.buscarNaClinica(termo, cpf.length() >= 3 ? cpf : "", PageRequest.of(0, 30)).stream()
                .map(mapper::paraPet).toList();
    }

    @Transactional(readOnly = true)
    public FichaPetDTO ficha(Long petId) {
        Pet pet = buscarPet(petId);
        return new FichaPetDTO(mapper.paraPet(pet), mapper.paraFicha(fichaRepository.findById(petId).orElse(null)),
                atendimentoRepository.findByPetIdOrderByIniciadoEmDesc(petId).stream().map(mapper::paraResumo).toList(),
                carteiraDeVacinas.doPet(petId, true),
                termoRepository.findByPetIdOrderByRegistradoEmDesc(petId).stream().map(mapper::paraTermo).toList());
    }

    @Transactional
    public FichaClinicaDTO atualizarFicha(Long petId, FichaClinicaRequestDTO dto) {
        buscarPetAtivo(petId);
        FichaClinica ficha = fichaRepository.findById(petId).orElseGet(() -> new FichaClinica(petId));
        if (!Objects.equals(ficha.getVersao(), dto.versao())) {
            throw new ConflitoException("os alertas mudaram em outra tela: recarregue para não perder nada");
        }
        ficha.atualizar(texto(dto.alergias()), texto(dto.problemasAtivos()), texto(dto.usoContinuo()),
                texto(dto.pendencias()), usuarioLogado(), agora());
        return mapper.paraFicha(fichaRepository.saveAndFlush(ficha));
    }

    /** Para o tutor: os atendimentos ASSINADOS do próprio pet (cópia do prontuário, gap P6). */
    @Transactional(readOnly = true)
    public List<AtendimentoResumoDTO> prontuarioDoTutor(Long petId) {
        Pet pet = buscarPet(petId);
        clienteService.buscarComPermissao(pet.getCliente().getId());
        return atendimentoRepository.findByPetIdOrderByIniciadoEmDesc(petId).stream()
                .filter(a -> a.getStatus() == StatusAtendimento.ASSINADO)
                .map(mapper::paraResumo).toList();
    }

    // ------------------------------------------------------------------ atendimento

    @Transactional
    public AtendimentoDTO abrir(Long petId, NovoAtendimentoRequestDTO dto) {
        Pet pet = buscarPetAtivo(petId);
        Atendimento a = atendimentoRepository.save(new Atendimento(pet, usuarioLogado(), dto.tipo(), agora()));
        return mapper.paraAtendimento(a, true);
    }

    @Transactional(readOnly = true)
    public List<AtendimentoResumoDTO> meusRascunhos() {
        return atendimentoRepository.rascunhosDe(usuarioLogadoService.atual().id()).stream().map(mapper::paraResumo).toList();
    }

    @Transactional(readOnly = true)
    public AtendimentoDTO buscar(Long id) {
        Atendimento a = buscarParaLer(id);
        return mapper.paraAtendimento(a, podeEditar(a));
    }

    /**
     * Salva o rascunho. Três travas, cada uma para um problema:
     * autora (só quem abriu edita), status (assinado não muda) e versão (duas abas não se atropelam).
     */
    @Transactional
    public AtendimentoDTO salvar(Long id, AtendimentoRequestDTO dto) {
        Atendimento a = buscarParaEditar(id, dto.versao());
        TermoConsentimento termo = dto.termoId() == null ? null : termoLivre(dto.termoId(), a);
        a.preencher(texto(dto.queixa()), texto(dto.subjetivo()), texto(dto.objetivo()), dto.pesoKg(), dto.temperatura(),
                texto(dto.avaliacao()), texto(dto.plano()), texto(dto.proximosPassos()), termo, agora());
        a.trocarPrescricoes(montarReceita(dto.prescricoes() == null ? List.of() : dto.prescricoes()));
        a.trocarExames(montarExames(dto.exames() == null ? List.of() : dto.exames()));
        atendimentoRepository.flush(); // grava agora para a resposta já levar a versão nova
        return mapper.paraAtendimento(a, true);
    }

    @Transactional
    public AtendimentoDTO assinar(Long id, long versao) {
        Atendimento a = buscarParaEditar(id, versao);
        TipoTermo exigido = a.getTipo().termoExigido();
        if (exigido != null) {
            TermoConsentimento t = a.getTermo();
            if (t == null || t.getTipo() != exigido || t.getStatus() != StatusTermo.ASSINADO) {
                throw new RegraNegocioException(a.getTipo().name().toLowerCase()
                        + " só com o termo de consentimento assinado pelo tutor");
            }
        }
        a.assinar(a.getVeterinario().getCrmv(), agora());
        atendimentoRepository.flush();
        return mapper.paraAtendimento(a, false);
    }

    @Transactional
    public AtendimentoDTO adicionarAdendo(Long id, AdendoRequestDTO dto) {
        Atendimento a = atendimentoRepository.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("atendimento não encontrado"));
        if (a.isRascunho()) {
            throw new RegraNegocioException("rascunho se corrige editando: adendo é para atendimento assinado");
        }
        Usuario autora = usuarioLogado();
        if (autora.getCrmv() == null || autora.getCrmv().isBlank()) {
            throw new RegraNegocioException("sem CRMV não há assinatura: peça ao dono para completar seu cadastro");
        }
        adendoRepository.save(new Adendo(a, dto.texto().trim(), autora, agora()));
        // Relê para a lista de adendos vir completa (o adendo é gravado pela tabela dele, não pelo atendimento).
        atendimentoRepository.flush();
        return buscar(id);
    }

    // ------------------------------------------------------------------ PDFs

    /** Cópia do prontuário (gap P6): só atendimento assinado. */
    @Transactional(readOnly = true)
    public byte[] pdfDoAtendimento(Long id) {
        Atendimento a = buscarParaLer(id);
        if (a.isRascunho()) {
            throw new RegraNegocioException("só atendimento assinado vira documento");
        }
        DocumentoPdf doc = new DocumentoPdf("Prontuário: atendimento #" + a.getId())
                .linha("Paciente", a.getPacienteNome() + " (" + a.getPacienteDescricao() + ")")
                .linha("Tutor", a.getTutorNome())
                .linha("Tipo", a.getTipo().name().toLowerCase())
                .linha("Início", a.getIniciadoEm().format(DATA_HORA))
                .linha("Peso", a.getPesoKg() == null ? null : a.getPesoKg().toPlainString().replace('.', ',') + " kg")
                .linha("Temperatura", a.getTemperatura() == null ? null : a.getTemperatura().toPlainString().replace('.', ',') + " °C")
                .secao("Queixa", a.getQueixa())
                .secao("S: subjetivo (relato do tutor)", a.getSubjetivo())
                .secao("O: objetivo (exame físico)", a.getObjetivo())
                .secao("A: avaliação", a.getAvaliacao())
                .secao("P: plano", a.getPlano())
                .secao("Próximos passos", a.getProximosPassos());
        if (!a.getPrescricoes().isEmpty()) {
            StringBuilder receita = new StringBuilder();
            for (PrescricaoItem item : a.getPrescricoes()) {
                receita.append("• ").append(item.getProdutoNome()).append(" (").append(item.getQuantidade())
                        .append(item.getProduto().getTipoVenda().name().equals("GRANEL") ? " g" : " un.").append("): ")
                        .append(item.getPosologia());
                if (item.getNumeroNotificacao() != null) {
                    receita.append(" · notificação ").append(item.getNumeroNotificacao());
                }
                receita.append('\n');
            }
            doc.secao("Receita", receita.toString().trim());
        }
        if (!a.getExames().isEmpty()) {
            doc.secao("Exames pedidos", String.join("\n", a.getExames().stream()
                    .map(e -> "• " + e.getExameTipo().getNome() + " · " + e.getParceiroIndicado().getNome()).toList()));
        }
        for (Adendo ad : a.getAdendos()) {
            doc.secao("Adendo de " + ad.getCriadoEm().format(DATA_HORA) + " · " + ad.getAutor().getNome() + " (" + ad.getCrmv() + ")",
                    ad.getTexto());
        }
        doc.assinatura(a.getVeterinario().getNome(), a.getCrmvAssinatura() + " · assinado em " + a.getAssinadoEm().format(DATA_HORA));
        return geradorPdf.gerar(doc);
    }

    /** Declaração de comparecimento (gap N4): entrada = início do atendimento, saída = assinatura. */
    @Transactional(readOnly = true)
    public byte[] declaracaoDeComparecimento(Long id) {
        Atendimento a = atendimentoRepository.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("atendimento não encontrado"));
        exigirTutorOuEquipe(a.getPet());
        if (a.getPet().getCliente().isAnonimizado() && usuarioLogadoService.atual().perfil() != Perfil.VETERINARIO) {
            throw new AcessoNegadoException("o cadastro foi removido: só a veterinária acessa os documentos");
        }
        if (a.isRascunho()) {
            if (usuarioLogadoService.atual().perfil() == Perfil.CLIENTE) {
                throw new RecursoNaoEncontradoException("atendimento não encontrado"); // rascunho não existe para o tutor
            }
            throw new RegraNegocioException("a declaração sai depois que o atendimento é assinado (é a hora da saída)");
        }
        DocumentoPdf doc = new DocumentoPdf("Declaração de comparecimento")
                .secao("", "Declaramos, para os devidos fins, que " + a.getTutorNome()
                        + " esteve nesta clínica acompanhando o animal " + a.getPacienteNome() + " no dia "
                        + a.getIniciadoEm().format(DATA) + ", das " + a.getIniciadoEm().toLocalTime().withSecond(0).withNano(0)
                        + " às " + a.getAssinadoEm().toLocalTime().withSecond(0).withNano(0) + ".")
                .assinatura(a.getVeterinario().getNome(), a.getCrmvAssinatura());
        return geradorPdf.gerar(doc);
    }

    // ------------------------------------------------------------------ apoio

    private Atendimento buscarParaLer(Long id) {
        Atendimento a = atendimentoRepository.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("atendimento não encontrado"));
        UsuarioLogado logado = usuarioLogadoService.atual();
        if (logado.perfil() == Perfil.VETERINARIO) {
            return a;
        }
        // Tutor: só o próprio pet (403) e só o que foi assinado (rascunho não existe para ele: 404).
        clienteService.buscarComPermissao(a.getPet().getCliente().getId());
        if (logado.perfil() != Perfil.CLIENTE) {
            throw new AcessoNegadoException("o conteúdo clínico é só da veterinária e do tutor");
        }
        if (a.isRascunho()) {
            throw new RecursoNaoEncontradoException("atendimento não encontrado");
        }
        return a;
    }

    private Atendimento buscarParaEditar(Long id, long versaoDaTela) {
        Atendimento a = atendimentoRepository.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("atendimento não encontrado"));
        if (!a.getVeterinario().getId().equals(usuarioLogadoService.atual().id())) {
            throw new AcessoNegadoException("só a veterinária que abriu o atendimento edita o rascunho");
        }
        if (!a.isRascunho()) {
            throw new RegraNegocioException("prontuário assinado não muda: registre um adendo");
        }
        if (a.getVersao() != versaoDaTela) {
            throw new ConflitoException("o rascunho mudou em outra tela: recarregue para não perder nada");
        }
        return a;
    }

    private boolean podeEditar(Atendimento a) {
        return a.isRascunho() && a.getVeterinario().getId().equals(usuarioLogadoService.atual().id());
    }

    private void exigirTutorOuEquipe(Pet pet) {
        Perfil perfil = usuarioLogadoService.atual().perfil();
        if (perfil == Perfil.CLIENTE) {
            clienteService.buscarComPermissao(pet.getCliente().getId());
        }
    }

    /** Termo do mesmo pet e que ainda não autorizou outro procedimento. */
    private TermoConsentimento termoLivre(Long termoId, Atendimento a) {
        TermoConsentimento t = termoRepository.findById(termoId)
                .orElseThrow(() -> new RegraNegocioException("termo não encontrado"));
        if (!t.getPet().getId().equals(a.getPet().getId())) {
            throw new RegraNegocioException("o termo é de outro pet");
        }
        if (atendimentoRepository.existsByTermoIdAndIdNot(termoId, a.getId())) {
            throw new RegraNegocioException("este termo já foi usado em outro atendimento: registre um novo");
        }
        return t;
    }

    private List<PrescricaoItem> montarReceita(List<PrescricaoRequestDTO> itens) {
        List<PrescricaoItem> receita = new ArrayList<>();
        Set<Long> vistos = new HashSet<>();
        for (PrescricaoRequestDTO item : itens) {
            if (!vistos.add(item.produtoId())) {
                throw new RegraNegocioException("o mesmo produto aparece duas vezes na receita: junte as quantidades");
            }
            Produto p = produtoRepository.findById(item.produtoId())
                    .orElseThrow(() -> new RegraNegocioException("produto não encontrado"));
            String notificacao = texto(item.numeroNotificacao());
            if (p.isControlado() && notificacao == null) {
                throw new RegraNegocioException("o " + p.getNome()
                        + " é controlado: informe o número da notificação de receita (MAPA)");
            }
            receita.add(new PrescricaoItem(p, item.quantidade(), item.posologia().trim(), notificacao));
        }
        return receita;
    }

    private List<PedidoExame> montarExames(List<ExamePedidoRequestDTO> pedidos) {
        List<PedidoExame> exames = new ArrayList<>();
        for (ExamePedidoRequestDTO e : pedidos) {
            ExameTipo tipo = exameTipoRepository.findById(e.exameTipoId()).filter(ExameTipo::isAtivo)
                    .orElseThrow(() -> new RegraNegocioException("exame não encontrado"));
            ParceiroExame parceiro = parceiroRepository.findById(e.parceiroId()).filter(ParceiroExame::isAtivo)
                    .orElseThrow(() -> new RegraNegocioException("parceiro não encontrado"));
            exames.add(new PedidoExame(tipo, parceiro));
        }
        return exames;
    }

    /** Para ler: o prontuário continua acessível mesmo com o pet desativado (guarda de 5 anos). */
    Pet buscarPet(Long petId) {
        return petRepository.buscarComTutor(petId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("pet não encontrado"));
    }

    /** Para abrir coisa nova: só pet ativo. */
    Pet buscarPetAtivo(Long petId) {
        Pet pet = buscarPet(petId);
        if (!pet.isAtivo()) {
            throw new RegraNegocioException("este pet está desativado");
        }
        return pet;
    }

    private Usuario usuarioLogado() {
        return usuarioRepository.getReferenceById(usuarioLogadoService.atual().id());
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }

    static String texto(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
