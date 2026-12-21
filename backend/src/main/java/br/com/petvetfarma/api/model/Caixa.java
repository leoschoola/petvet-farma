package br.com.petvetfarma.api.model;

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
 * O caixa do dia: abre com um fundo de troco e fecha com a contagem do dinheiro.
 * Só existe um aberto por vez (índice único parcial no banco).
 */
@Entity
@Table(name = "caixa")
public class Caixa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusCaixa status;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "aberto_por", nullable = false)
    private Usuario abertoPor;

    @Column(name = "aberto_em", nullable = false)
    private LocalDateTime abertoEm;

    @Column(name = "valor_abertura", nullable = false, precision = 12, scale = 2)
    private BigDecimal valorAbertura;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "fechado_por")
    private Usuario fechadoPor;

    @Column(name = "fechado_em")
    private LocalDateTime fechadoEm;

    @Column(name = "valor_esperado", precision = 12, scale = 2)
    private BigDecimal valorEsperado;

    @Column(name = "valor_contado", precision = 12, scale = 2)
    private BigDecimal valorContado;

    @Column(precision = 12, scale = 2)
    private BigDecimal diferenca;

    @Column(length = 200)
    private String justificativa;

    protected Caixa() {
    }

    public Caixa(Usuario abertoPor, LocalDateTime abertoEm, BigDecimal valorAbertura) {
        this.status = StatusCaixa.ABERTO;
        this.abertoPor = abertoPor;
        this.abertoEm = abertoEm;
        this.valorAbertura = valorAbertura;
    }

    /** Fecha de vez: depois disso o caixa não aceita venda nem lançamento. */
    public void fechar(Usuario usuario, LocalDateTime quando, BigDecimal esperado, BigDecimal contado,
                       String justificativa) {
        if (status != StatusCaixa.ABERTO) {
            throw new IllegalStateException("caixa já fechado");
        }
        this.status = StatusCaixa.FECHADO;
        this.fechadoPor = usuario;
        this.fechadoEm = quando;
        this.valorEsperado = esperado;
        this.valorContado = contado;
        this.diferenca = contado.subtract(esperado);
        this.justificativa = justificativa;
    }

    public boolean isAberto() {
        return status == StatusCaixa.ABERTO;
    }

    public Long getId() { return id; }
    public StatusCaixa getStatus() { return status; }
    public Usuario getAbertoPor() { return abertoPor; }
    public LocalDateTime getAbertoEm() { return abertoEm; }
    public BigDecimal getValorAbertura() { return valorAbertura; }
    public Usuario getFechadoPor() { return fechadoPor; }
    public LocalDateTime getFechadoEm() { return fechadoEm; }
    public BigDecimal getValorEsperado() { return valorEsperado; }
    public BigDecimal getValorContado() { return valorContado; }
    public BigDecimal getDiferenca() { return diferenca; }
    public String getJustificativa() { return justificativa; }

    /** Só para testes de unidade, onde não há banco para gerar o id. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
