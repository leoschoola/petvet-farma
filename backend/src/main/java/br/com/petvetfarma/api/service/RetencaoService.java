package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.ClienteSumidoDTO;
import br.com.petvetfarma.api.dto.MensagemDTO;
import br.com.petvetfarma.api.exception.ConflitoException;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.exception.RegraNegocioException;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Mensagem;
import br.com.petvetfarma.api.model.TipoMensagem;
import br.com.petvetfarma.api.model.VacinaAplicada;
import br.com.petvetfarma.api.repository.ClienteRepository;
import br.com.petvetfarma.api.repository.MensagemRepository;
import br.com.petvetfarma.api.repository.RetencaoRepository;
import br.com.petvetfarma.api.repository.RetencaoRepository.Ausencia;
import br.com.petvetfarma.api.repository.VacinaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Traz o cliente de volta: lembrete de vacina e convite para quem sumiu. Este service decide QUEM recebe e o texto;
 * a fila ({@link MensagemService}) cuida do envio.
 */
@Service
public class RetencaoService {

    static final List<Integer> CORTES = List.of(30, 60, 90);
    static final int DIAS_ANTES_DA_VACINA = 7;
    /** O job tem uma semana para alcançar quem cruzou um corte; assim a estreia não escreve para a base inteira. */
    static final int FOLGA_DO_CORTE = 7;
    private static final int LIMITE = 500;
    private static final String SAIR = " Não quer mais receber? Desative em Minha conta ou avise na loja.";
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private final RetencaoRepository retencaoRepository;
    private final ClienteRepository clienteRepository;
    private final VacinaRepository vacinaRepository;
    private final MensagemRepository mensagemRepository;
    private final MensagemService mensagemService;
    private final Clock relogio;

    public RetencaoService(RetencaoRepository retencaoRepository, ClienteRepository clienteRepository,
                           VacinaRepository vacinaRepository, MensagemRepository mensagemRepository,
                           MensagemService mensagemService, Clock relogio) {
        this.retencaoRepository = retencaoRepository;
        this.clienteRepository = clienteRepository;
        this.vacinaRepository = vacinaRepository;
        this.mensagemRepository = mensagemRepository;
        this.mensagemService = mensagemService;
        this.relogio = relogio;
    }

    @Transactional(readOnly = true)
    public List<ClienteSumidoDTO> sumidos(int dias) {
        if (!CORTES.contains(dias)) {
            throw new RegraNegocioException("escolha 30, 60 ou 90 dias");
        }
        List<Ausencia> ausencias = retencaoRepository.semVisitaDesde(limiteDe(dias), LIMITE);
        Map<Long, Cliente> clientes = clientesDe(ausencias);
        Set<String> avisados = mensagemRepository.chavesAtivas(ausencias.stream().map(this::chave).toList(),
                LocalDateTime.now(relogio));
        return ausencias.stream().map(a -> {
            Cliente c = clientes.get(a.clienteId());
            return new ClienteSumidoDTO(c.getId(), c.getNome(), c.getTelefone(), a.ultimaVisita().toLocalDate(), dias(a),
                    c.isConsentimentoWhatsapp(), avisados.contains(chave(a)), convite(c, a));
        }).toList();
    }

    /** Para o painel: a lista é cortada em {@value #LIMITE}, o total não. */
    @Transactional(readOnly = true)
    public long contarSumidos() {
        return retencaoRepository.contarSemVisitaDesde(limiteDe(CORTES.getFirst()));
    }

    /** O dono escolheu escrever para um cliente. Vale a mesma chave do job: ninguém recebe o convite duas vezes. */
    @Transactional
    public MensagemDTO convidar(Long clienteId) {
        Cliente cliente = clienteRepository.findById(clienteId).filter(c -> !c.isAnonimizado())
                .orElseThrow(() -> new RecursoNaoEncontradoException("cliente não encontrado"));
        Ausencia ausencia = retencaoRepository.doCliente(clienteId).filter(a -> dias(a) >= CORTES.getFirst())
                .orElseThrow(() -> new RegraNegocioException("este cliente não está sumido"));
        if (!cliente.isConsentimentoWhatsapp()) {
            throw new RegraNegocioException("o cliente não aceitou receber mensagens pelo WhatsApp");
        }
        String chave = chave(ausencia);
        if (!mensagemService.enfileirar(cliente, TipoMensagem.SUMIDO, chave, convite(cliente, ausencia))) {
            throw new ConflitoException("este cliente já recebeu o convite desta fase");
        }
        Mensagem m = mensagemRepository.findByChave(chave).orElseThrow();
        return mensagemService.paraDto(m);
    }

    /** Job diário: doses que vencem de hoje a 7 dias. A chave é a dose, então rodar todo dia avisa uma vez só. */
    @Transactional
    public int enfileirarLembretesDeVacina() {
        LocalDate hoje = hoje();
        int novas = 0;
        for (VacinaAplicada v : vacinaRepository.proximasAte(hoje.plusDays(DIAS_ANTES_DA_VACINA))) {
            if (v.getProximaDose().isBefore(hoje)) {
                continue; // atrasada: aparece no painel, mas o robô não fica cobrando
            }
            Cliente tutor = v.getPet().getCliente();
            String texto = "Oi, " + primeiroNome(tutor) + "! A vacina " + v.getTipo().getNome() + " de " + v.getPet().getNome()
                    + " vence em " + v.getProximaDose().format(DIA) + ". Venha à PetVet Farma, de segunda a sábado, das 9h às 19h."
                    + SAIR;
            if (mensagemService.enfileirar(tutor, TipoMensagem.VACINA, "vacina:" + v.getId(), texto)) {
                novas++;
            }
        }
        return novas;
    }

    /** Job diário: quem acabou de completar 30, 60 ou 90 dias sem aparecer. */
    @Transactional
    public int enfileirarConvites() {
        List<Ausencia> ausencias = retencaoRepository
                .semVisitaDesde(limiteDe(CORTES.getFirst()), Integer.MAX_VALUE).stream()
                .filter(a -> dias(a) - corte(a) < FOLGA_DO_CORTE).toList();
        Map<Long, Cliente> clientes = clientesDe(ausencias);
        int novas = 0;
        for (Ausencia a : ausencias) {
            Cliente c = clientes.get(a.clienteId());
            if (mensagemService.enfileirar(c, TipoMensagem.SUMIDO, chave(a), convite(c, a))) {
                novas++;
            }
        }
        return novas;
    }

    private String convite(Cliente cliente, Ausencia a) {
        String nome = primeiroNome(cliente);
        return switch (corte(a)) {
            case 30 -> "Oi, " + nome + "! Faz um mês da sua última visita à PetVet Farma. A ração está acabando? "
                    + "Entregamos em casa ou deixamos separado para você.";
            case 60 -> "Oi, " + nome + "! Sentimos sua falta na PetVet Farma. Como está seu pet? "
                    + "Se precisar de ração, remédio ou consulta, estamos aqui.";
            default -> "Oi, " + nome + "! Faz um tempo que não nos vemos. Que tal conferir as vacinas e o vermífugo do seu pet? "
                    + "A PetVet Farma está de portas abertas.";
        } + SAIR;
    }

    /** A data da última visita entra na chave: se o cliente voltar e sumir de novo, começa outra história. */
    private String chave(Ausencia a) {
        return "sumido:" + a.clienteId() + ":" + a.ultimaVisita().toLocalDate() + ":" + corte(a);
    }

    private int corte(Ausencia a) {
        long dias = dias(a);
        return CORTES.stream().filter(c -> c <= dias).reduce((x, y) -> y).orElse(CORTES.getFirst());
    }

    private long dias(Ausencia a) {
        return ChronoUnit.DAYS.between(a.ultimaVisita().toLocalDate(), hoje());
    }

    private Map<Long, Cliente> clientesDe(List<Ausencia> ausencias) {
        return clienteRepository.findAllById(ausencias.stream().map(Ausencia::clienteId).toList()).stream()
                .collect(Collectors.toMap(Cliente::getId, Function.identity()));
    }

    private static String primeiroNome(Cliente c) {
        return c.getNome().trim().split("\\s+")[0];
    }

    /** Quem não vem há N dias fez a última visita antes deste instante. */
    private LocalDateTime limiteDe(int dias) {
        return hoje().minusDays(dias - 1L).atStartOfDay();
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio);
    }
}
