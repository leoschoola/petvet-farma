package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;

/** Quanto a maquininha cobra (em %) por forma e número de parcelas. Dado só do dono. */
@Entity
@Table(name = "taxa_cartao")
public class TaxaCartao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private FormaPagamento forma;

    @Column(nullable = false)
    private short parcelas;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal percentual;

    protected TaxaCartao() {
    }

    public TaxaCartao(FormaPagamento forma, int parcelas, BigDecimal percentual) {
        this.forma = forma;
        this.parcelas = (short) parcelas;
        this.percentual = percentual;
    }

    public void alterarPercentual(BigDecimal percentual) {
        this.percentual = percentual;
    }

    public Long getId() { return id; }
    public FormaPagamento getForma() { return forma; }
    public int getParcelas() { return parcelas; }
    public BigDecimal getPercentual() { return percentual; }
}
