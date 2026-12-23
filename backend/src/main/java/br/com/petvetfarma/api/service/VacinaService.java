package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.AnularVacinaRequestDTO;
import br.com.petvetfarma.api.dto.VacinaDTO;
import br.com.petvetfarma.api.dto.VacinaProximaDTO;
import br.com.petvetfarma.api.dto.VacinaRequestDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.mapper.ClinicaMapper;
import br.com.petvetfarma.api.model.Pet;
import br.com.petvetfarma.api.model.VacinaAnulacao;
import br.com.petvetfarma.api.model.VacinaAplicada;
import br.com.petvetfarma.api.repository.UsuarioRepository;
import br.com.petvetfarma.api.repository.VacinaAnulacaoRepository;
import br.com.petvetfarma.api.repository.VacinaRepository;
import br.com.petvetfarma.api.security.UsuarioLogadoService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Carteira de vacinas: a veterinária registra; tutor e balcão consultam (gap P7: vacina não é conteúdo clínico). */
@Service
public class VacinaService {

    static final int DIAS_MAXIMOS_LEMBRETE = 90;

    private final VacinaRepository vacinaRepository;
    private final VacinaAnulacaoRepository anulacaoRepository;
    private final CarteiraDeVacinas carteiraDeVacinas;
    private final ClinicaService clinicaService;
    private final ClienteService clienteService;
    private final UsuarioRepository usuarioRepository;
    private final UsuarioLogadoService usuarioLogadoService;
    private final ClinicaMapper mapper;
    private final Clock relogio;

    public VacinaService(VacinaRepository vacinaRepository, VacinaAnulacaoRepository anulacaoRepository,
                         CarteiraDeVacinas carteiraDeVacinas, ClinicaService clinicaService, ClienteService clienteService,
                         UsuarioRepository usuarioRepository, UsuarioLogadoService usuarioLogadoService,
                         ClinicaMapper mapper, Clock relogio) {
        this.vacinaRepository = vacinaRepository;
        this.anulacaoRepository = anulacaoRepository;
        this.carteiraDeVacinas = carteiraDeVacinas;
        this.clinicaService = clinicaService;
        this.clienteService = clienteService;
        this.usuarioRepository = usuarioRepository;
        this.usuarioLogadoService = usuarioLogadoService;
        this.mapper = mapper;
        this.relogio = relogio;
    }

    @Transactional
    public VacinaDTO registrar(Long petId, VacinaRequestDTO dto) {
        Pet pet = clinicaService.buscarPetAtivo(petId);
        LocalDate hoje = LocalDate.now(relogio);
        if (!dto.tipo().serve(pet.getEspecie())) {
            throw new RegraNegocioException("a vacina " + dto.tipo().getNome() + " não é para "
                    + (pet.getEspecie().name().equals("CAO") ? "cães" : "gatos"));
        }
        if (dto.aplicadaEm().isAfter(hoje)) {
            throw new RegraNegocioException("a data da aplicação não pode ser no futuro");
        }
        if (dto.aplicadaEm().isBefore(pet.getDataNascimento())) {
            throw new RegraNegocioException("a aplicação é anterior ao nascimento do pet, confira a data");
        }
        LocalDate proxima = dto.proximaDose() != null ? dto.proximaDose()
                : dto.aplicadaEm().plusDays(dto.tipo().getIntervaloDias());
        if (!proxima.isAfter(dto.aplicadaEm())) {
            throw new RegraNegocioException("a próxima dose precisa ser depois da aplicação");
        }
        String lote = dto.lote() == null || dto.lote().isBlank() ? null : dto.lote().trim().toUpperCase();
        VacinaAplicada v = new VacinaAplicada(pet, dto.tipo(), dto.aplicadaEm(), proxima, lote,
                !Boolean.FALSE.equals(dto.naLoja()), usuarioRepository.getReferenceById(usuarioLogadoService.atual().id()),
                LocalDateTime.now(relogio));
        Long id = vacinaRepository.save(v).getId();
        return carteiraDeVacinas.doPet(petId, true).stream().filter(x -> x.id().equals(id)).findFirst().orElseThrow();
    }

    /** Vacina não se edita nem se apaga: o registro errado é anulado, com motivo, e o certo entra como novo. */
    @Transactional
    public VacinaDTO anular(Long vacinaId, AnularVacinaRequestDTO dto) {
        VacinaAplicada v = vacinaRepository.findById(vacinaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("vacina não encontrada"));
        if (anulacaoRepository.existsById(vacinaId)) {
            throw new ConflitoException("este registro já foi anulado");
        }
        VacinaAnulacao a = anulacaoRepository.saveAndFlush(new VacinaAnulacao(vacinaId, dto.motivo().trim(),
                usuarioRepository.getReferenceById(usuarioLogadoService.atual().id()), LocalDateTime.now(relogio)));
        return mapper.paraVacina(v, false, a.getMotivo());
    }

    /** Tutor vê só os próprios pets; a equipe vê qualquer um (a regra de posse é a do cliente). */
    @Transactional(readOnly = true)
    public List<VacinaDTO> carteira(Long petId) {
        Pet pet = clinicaService.buscarPet(petId);
        clienteService.buscarComPermissao(pet.getCliente().getId());
        return carteiraDeVacinas.doPet(petId, false);
    }

    @Transactional(readOnly = true)
    public List<VacinaProximaDTO> proximas(int dias) {
        if (dias < 1 || dias > DIAS_MAXIMOS_LEMBRETE) {
            throw new RegraNegocioException("escolha de 1 a " + DIAS_MAXIMOS_LEMBRETE + " dias");
        }
        LocalDate hoje = LocalDate.now(relogio);
        return vacinaRepository.proximasAte(hoje.plusDays(dias)).stream().map(v -> mapper.paraProxima(v, hoje)).toList();
    }
}
