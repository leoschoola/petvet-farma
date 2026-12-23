package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Uma linha da fila de WhatsApp (outbox, decisão 0008). Quem cria é um INSERT ... ON CONFLICT no repositório;
 * aqui ficam as mudanças de estado do envio.
 */
@Entity
@Table(name = "mensagem")
public class Mensagem {

    /** Espera antes de cada nova tentativa. Cresce para não martelar um serviço que está fora do ar. */
    private static final Duration[] ESPERAS = {Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(20),
            Duration.ofMinutes(60)};
    static final int MAX_TENTATIVAS = ESPERAS.length + 1;
    /** Sem resposta em 5 minutos, o processo que reservou deve ter caído: outra rodada pega a mensagem. */
    private static final Duration RESERVA = Duration.ofMinutes(5);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoMensagem tipo;

    @Column(nullable = false, length = 80)
    private String chave;

    @Column(nullable = false, length = 600)
    private String texto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusMensagem status = StatusMensagem.PENDENTE;

    @Column(nullable = false)
    private short tentativas;

    @Column(name = "proxima_tentativa_em", nullable = false)
    private LocalDateTime proximaTentativaEm;

    @Column(name = "expira_em", nullable = false)
    private LocalDateTime expiraEm;

    @Column(length = 120)
    private String motivo;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    @Column(name = "enviada_em")
    private LocalDateTime enviadaEm;

    protected Mensagem() {
    }

    public Mensagem(Cliente cliente, TipoMensagem tipo, String chave, String texto, LocalDateTime agora) {
        this.cliente = cliente;
        this.tipo = tipo;
        this.chave = chave;
        this.texto = texto;
        this.criadoEm = agora;
        this.proximaTentativaEm = agora;
        this.expiraEm = agora.plus(tipo.getValidade());
    }

    /**
     * Última conferência antes de enviar, com a linha travada. Devolve true se é para enviar; senão a mensagem
     * já foi encerrada (venceu, o cliente retirou o consentimento ou acabaram as tentativas).
     */
    public boolean reservarParaEnvio(LocalDateTime agora) {
        if (!cliente.isConsentimentoWhatsapp()) {
            encerrar(StatusMensagem.CANCELADA, "o cliente não aceita mais mensagens");
        } else if (agora.isAfter(expiraEm)) {
            encerrar(StatusMensagem.CANCELADA, "passou da hora de avisar");
        } else if (tentativas >= MAX_TENTATIVAS) {
            encerrar(StatusMensagem.FALHOU, "o WhatsApp não respondeu");
        } else {
            this.status = StatusMensagem.ENVIANDO;
            this.tentativas++;
            this.proximaTentativaEm = agora.plus(RESERVA);
            return true;
        }
        return false;
    }

    public void confirmarEnvio(LocalDateTime agora) {
        this.status = StatusMensagem.ENVIADA;
        this.enviadaEm = agora;
        this.motivo = null;
    }

    /** Falha passageira (rede, serviço fora do ar): agenda outra tentativa, até o limite. */
    public void agendarNovaTentativa(LocalDateTime agora) {
        if (tentativas >= MAX_TENTATIVAS) {
            encerrar(StatusMensagem.FALHOU, "o WhatsApp não respondeu");
        } else {
            this.status = StatusMensagem.PENDENTE;
            this.proximaTentativaEm = agora.plus(ESPERAS[tentativas - 1]);
        }
    }

    /** Falha definitiva (número sem WhatsApp): insistir não adianta. */
    public void falharDeVez(String motivo) {
        encerrar(StatusMensagem.FALHOU, motivo);
    }

    /** Falhou, mas o texto ainda faz sentido: "saiu para entrega" de anteontem não pode sair hoje. */
    public boolean podeReabrir(LocalDateTime agora) {
        return status == StatusMensagem.FALHOU && !agora.isAfter(expiraEm);
    }

    /** O dono pediu para tentar de novo (ex.: depois de corrigir o telefone). O prazo original continua valendo. */
    public void reabrir(LocalDateTime agora) {
        if (status != StatusMensagem.FALHOU) {
            throw new RegraNegocioException("só dá para reenviar mensagem que falhou");
        }
        if (!podeReabrir(agora)) {
            throw new RegraNegocioException("esta mensagem já passou da hora de avisar");
        }
        this.status = StatusMensagem.PENDENTE;
        this.tentativas = 0;
        this.motivo = null;
        this.proximaTentativaEm = agora;
    }

    private void encerrar(StatusMensagem fim, String motivo) {
        this.status = fim;
        this.motivo = motivo;
    }

    public Long getId() { return id; }
    public Cliente getCliente() { return cliente; }
    public TipoMensagem getTipo() { return tipo; }
    public String getChave() { return chave; }
    public String getTexto() { return texto; }
    public StatusMensagem getStatus() { return status; }
    public int getTentativas() { return tentativas; }
    public LocalDateTime getProximaTentativaEm() { return proximaTentativaEm; }
    public LocalDateTime getExpiraEm() { return expiraEm; }
    public String getMotivo() { return motivo; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public LocalDateTime getEnviadaEm() { return enviadaEm; }
}
