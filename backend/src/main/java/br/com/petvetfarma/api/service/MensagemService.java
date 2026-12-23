package br.com.petvetfarma.api.service;

import br.com.petvetfarma.api.dto.MensagemDTO;
import br.com.petvetfarma.api.exception.RecursoNaoEncontradoException;
import br.com.petvetfarma.api.model.Cliente;
import br.com.petvetfarma.api.model.Mensagem;
import br.com.petvetfarma.api.model.StatusMensagem;
import br.com.petvetfarma.api.model.TipoMensagem;
import br.com.petvetfarma.api.repository.MensagemRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** A fila de mensagens. Cada método é uma transação curta; nenhuma delas fala com o WhatsApp. */
@Service
public class MensagemService {

    static final int LISTA = 50;
    /** Horário da loja (seg a sáb, 9h às 19h): fora dele, lembrete e convite esperam. */
    private static final int ABRE = 9;
    private static final int FECHA = 19;

    private final MensagemRepository repository;
    private final Clock relogio;

    public MensagemService(MensagemRepository repository, Clock relogio) {
        this.repository = repository;
        this.relogio = relogio;
    }

    /** O que o envio precisa saber, já fora da transação. A tentativa identifica quem reservou. */
    public record Envio(Long id, int tentativa, String telefone, String texto, String chave) {
    }

    /**
     * Grava na fila dentro da transação de quem chamou (MANDATORY: sem transação aberta, erro). É a ideia do
     * outbox: o pedido e o aviso são gravados juntos ou nenhum dos dois é.
     *
     * @return false se o cliente não aceita mensagens ou se este aviso já está na fila
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean enfileirar(Cliente cliente, TipoMensagem tipo, String chave, String texto) {
        if (!cliente.isConsentimentoWhatsapp()) {
            return false; // LGPD: sem consentimento, nem entra na fila
        }
        LocalDateTime agora = agora();
        return repository.enfileirar(cliente.getId(), tipo.name(), chave, texto, agora, agora.plus(tipo.getValidade())) == 1;
    }

    /** Reserva um lote para este processo enviar. A trava acaba no commit; quem protege depois é o status ENVIANDO. */
    @Transactional
    public List<Envio> reservar(int limite) {
        LocalDateTime agora = agora();
        List<Envio> envios = new ArrayList<>();
        for (Mensagem m : repository.travarProximas(agora, horarioComercial(agora), limite)) {
            if (m.reservarParaEnvio(agora)) {
                envios.add(new Envio(m.getId(), m.getTentativas(), "55" + m.getCliente().getTelefone(), m.getTexto(), m.getChave()));
            }
        }
        return envios;
    }

    @Transactional
    public void confirmar(Envio envio) {
        seAindaForMinha(envio, m -> m.confirmarEnvio(agora()));
    }

    @Transactional
    public void tentarDepois(Envio envio) {
        seAindaForMinha(envio, m -> m.agendarNovaTentativa(agora()));
    }

    @Transactional
    public void falhar(Envio envio, String motivo) {
        seAindaForMinha(envio, m -> m.falharDeVez(motivo));
    }

    @Transactional(readOnly = true)
    public List<MensagemDTO> listar(StatusMensagem status) {
        PageRequest pagina = PageRequest.of(0, LISTA);
        return (status == null ? repository.findAllByOrderByCriadoEmDescIdDesc(pagina)
                : repository.findByStatusOrderByCriadoEmDescIdDesc(status, pagina)).stream().map(MensagemService::paraDto).toList();
    }

    @Transactional
    public MensagemDTO reenviar(Long id) {
        Mensagem m = repository.travar(id).orElseThrow(() -> new RecursoNaoEncontradoException("mensagem não encontrada"));
        m.reabrir(agora());
        return paraDto(m);
    }

    /** Se a resposta demorou e outra rodada já pegou a mensagem, este resultado chegou tarde e é ignorado. */
    private void seAindaForMinha(Envio envio, Consumer<Mensagem> mudanca) {
        repository.travar(envio.id())
                .filter(m -> m.getStatus() == StatusMensagem.ENVIANDO && m.getTentativas() == envio.tentativa())
                .ifPresent(mudanca);
    }

    static boolean horarioComercial(LocalDateTime agora) {
        return agora.getDayOfWeek() != DayOfWeek.SUNDAY && agora.getHour() >= ABRE && agora.getHour() < FECHA;
    }

    static MensagemDTO paraDto(Mensagem m) {
        return new MensagemDTO(m.getId(), m.getCliente().getId(), m.getCliente().getNome(), m.getTipo(), m.getTexto(),
                m.getStatus(), m.getTentativas(), m.getMotivo(), m.getCriadoEm(), m.getEnviadaEm());
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
