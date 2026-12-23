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
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Sangria ou suprimento. Imutável, como o livro-razão do estoque. */
@Entity
@Immutable
@Table(name = "caixa_lancamento")
public class CaixaLancamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caixa_id", nullable = false)
    private Caixa caixa;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private TipoLancamentoCaixa tipo;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 200)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected CaixaLancamento() {
    }

    public CaixaLancamento(Caixa caixa, TipoLancamentoCaixa tipo, BigDecimal valor, String motivo, Usuario usuario,
                           LocalDateTime criadoEm) {
        this.caixa = caixa;
        this.tipo = tipo;
        this.valor = valor;
        this.motivo = motivo;
        this.usuario = usuario;
        this.criadoEm = criadoEm;
    }

    public Long getId() { return id; }
    public Caixa getCaixa() { return caixa; }
    public TipoLancamentoCaixa getTipo() { return tipo; }
    public BigDecimal getValor() { return valor; }
    public String getMotivo() { return motivo; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
}
