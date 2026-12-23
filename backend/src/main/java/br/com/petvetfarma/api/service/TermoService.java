package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.TermoDTO;
import br.com.petvetfarma.api.dto.TermoRequestDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClinicaMapper;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.StatusTermo;
import br.com.petvetfarma.api.model.TermoConsentimento;
import br.com.petvetfarma.api.model.TipoTermo;
import br.com.petvetfarma.api.pdf.DocumentoPdf;
import br.com.petvetfarma.api.pdf.GeradorPdf;
import br.com.petvetfarma.api.repository.TermoRepository;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/** Termos de consentimento: cirurgia e eutanásia só começam com o termo assinado (a recusa também fica registrada). */
@Service
public class TermoService {

    private final TermoRepository termoRepository;
    private final ClinicaService clinicaService;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final ClinicaMapper mapper;
    private final GeradorPdf geradorPdf;
    private final Clock relogio;

    public TermoService(TermoRepository termoRepository, ClinicaService clinicaService, UsuarioRepository usuarioRepository,
                        UsuarioLogadoService usuarioLogadoService, ClinicaMapper mapper, GeradorPdf geradorPdf,
                        Clock relogio) {
        this.termoRepository = termoRepository;
        this.clinicaService = clinicaService;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.mapper = mapper;
        this.geradorPdf = geradorPdf;
        this.relogio = relogio;
    }

    @Transactional
    public TermoDTO registrar(Long petId, TermoRequestDTO dto) {
        Pet pet = clinicaService.buscarPetAtivo(petId);
        String t1 = ClinicaService.texto(dto.testemunha1());
        String t2 = ClinicaService.texto(dto.testemunha2());
        if (dto.status() == StatusTermo.RECUSADO && (t1 == null || t2 == null)) {
            throw new RegraNegocioException("na recusa, informe as duas testemunhas");
        }
        if (dto.status() == StatusTermo.ASSINADO) {
            t1 = null;
            t2 = null;
        }
        TermoConsentimento termo = new TermoConsentimento(pet, dto.tipo(), dto.procedimento().trim(), dto.riscos().trim(),
                dto.status(), dto.responsavelNome().trim(), t1, t2,
                usuarioRepository.getReferenceById(usuarioLogadoService.atual().id()), LocalDateTime.now(relogio));
        return mapper.paraTermo(termoRepository.save(termo));
    }

    @Transactional(readOnly = true)
    public List<TermoDTO> buscar(String busca) {
        String termo = busca == null ? "" : busca.trim();
        String cpf = termo.replaceAll("\\D", "");
        return termoRepository.buscar(termo, cpf.length() >= 3 ? cpf : "", PageRequest.of(0, 50)).stream()
                .map(mapper::paraTermo).toList();
    }

    @Transactional(readOnly = true)
    public byte[] pdf(Long id) {
        TermoConsentimento t = termoRepository.buscarCompleto(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("termo não encontrado"));
        DocumentoPdf doc = documento(t.getPet(), t.getResponsavelNome(), t.getTipo(), t.getProcedimento(), t.getRiscos())
                .linha("Situação", t.getStatus() == StatusTermo.ASSINADO ? "assinado pelo responsável" : "recusado pelo responsável")
                .linha("Registrado em", t.getRegistradoEm().format(ClinicaService.DATA_HORA) + " por " + t.getRegistradoPor().getNome())
                .assinatura(t.getResponsavelNome(), "responsável pelo animal");
        if (t.getStatus() == StatusTermo.RECUSADO) {
            doc.assinatura(t.getTestemunha1(), "testemunha").assinatura(t.getTestemunha2(), "testemunha");
        }
        return geradorPdf.gerar(doc);
    }

    /** Termo em branco, para assinar no papel antes da cirurgia. */
    @Transactional(readOnly = true)
    public byte[] modelo(Long petId, TipoTermo tipo, String procedimento) {
        Pet pet = clinicaService.buscarPet(petId);
        return geradorPdf.gerar(documento(pet, pet.getCliente().getNome(), tipo, procedimento == null || procedimento.isBlank()
                ? "______________________________" : procedimento.trim(), null)
                .assinatura(pet.getCliente().getNome(), "responsável pelo animal"));
    }

    /** O responsável vem de quem chama: no termo assinado é quem assinou, mesmo que o cadastro tenha sido removido. */
    private DocumentoPdf documento(Pet pet, String responsavel, TipoTermo tipo, String procedimento, String riscos) {
        String nomeTipo = switch (tipo) {
            case ANESTESIA -> "anestesia";
            case CIRURGIA -> "cirurgia";
            case EUTANASIA -> "eutanásia";
        };
        return new DocumentoPdf("Termo de consentimento: " + nomeTipo)
                .linha("Animal", pet.getNome() + " (" + pet.getRaca().getNome() + ")")
                .linha("Responsável", responsavel)
                .linha("Procedimento", procedimento)
                .secao("Riscos explicados", riscos)
                .secao("Declaração", "Declaro que fui informado(a) sobre o procedimento, seus riscos e alternativas, "
                        + "tive a oportunidade de tirar minhas dúvidas e tomo minha decisão de forma livre.");
    }
}
