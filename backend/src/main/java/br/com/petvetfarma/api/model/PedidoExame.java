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

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Exame que a veterinária pediu a um parceiro. Guarda o preço cobrado (retrato da tabela) e, depois
 * da conferência do dono, quem fez de verdade e quanto custou. Margem = cobrado − custo.
 */
@Entity
@Table(name = "pedido_exame")
public class PedidoExame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atendimento_id", nullable = false)
    private Atendimento atendimento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exame_tipo_id", nullable = false)
    private ExameTipo exameTipo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "parceiro_indicado_id", nullable = false)
    private ParceiroExame parceiroIndicado;

    @Column(name = "valor_cobrado", nullable = false, precision = 10, scale = 2)
    private BigDecimal valorCobrado;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusExame status = StatusExame.A_CONFERIR;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parceiro_id")
    private ParceiroExame parceiro;

    @Column(precision = 10, scale = 2)
    private BigDecimal custo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "conferido_por")
    private Usuario conferidoPor;

    @Column(name = "conferido_em")
    private LocalDateTime conferidoEm;

    protected PedidoExame() {
    }

    public PedidoExame(ExameTipo exameTipo, ParceiroExame parceiroIndicado) {
        this.exameTipo = exameTipo;
        this.parceiroIndicado = parceiroIndicado;
        this.valorCobrado = exameTipo.getPreco();
    }

    void vincular(Atendimento atendimento) {
        this.atendimento = atendimento;
    }

    /** O dono confirma quem fez (pode ser outro parceiro) e quanto o parceiro cobrou. Uma vez só. */
    public void conferir(ParceiroExame parceiro, BigDecimal custo, Usuario dono, LocalDateTime agora) {
        if (status == StatusExame.CONFERIDO) {
            throw new RegraNegocioException("este exame já foi conferido");
        }
        this.parceiro = parceiro;
        this.custo = custo;
        this.conferidoPor = dono;
        this.conferidoEm = agora;
        this.status = StatusExame.CONFERIDO;
    }

    public BigDecimal getMargem() {
        return custo == null ? null : valorCobrado.subtract(custo);
    }

    public Long getId() { return id; }
    public Atendimento getAtendimento() { return atendimento; }
    public ExameTipo getExameTipo() { return exameTipo; }
    public ParceiroExame getParceiroIndicado() { return parceiroIndicado; }
    public BigDecimal getValorCobrado() { return valorCobrado; }
    public StatusExame getStatus() { return status; }
    public ParceiroExame getParceiro() { return parceiro; }
    public BigDecimal getCusto() { return custo; }
    public LocalDateTime getConferidoEm() { return conferidoEm; }
}
