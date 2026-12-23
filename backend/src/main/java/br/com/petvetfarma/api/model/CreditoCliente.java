package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** Linha do extrato de crédito na loja: positiva quando o crédito entra, negativa quando é usado. */
@Entity
@Immutable
@Table(name = "credito_cliente")
public class CreditoCliente {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 200)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected CreditoCliente() {
    }

    public CreditoCliente(Cliente cliente, BigDecimal valor, String motivo, Pedido pedido, LocalDateTime criadoEm) {
        if (valor.signum() == 0) {
            throw new IllegalArgumentException("lançamento de crédito não pode ser zero");
        }
        this.cliente = cliente;
        this.valor = valor;
        this.motivo = motivo;
        this.pedido = pedido;
        this.criadoEm = criadoEm;
    }

    public Long getId() { return id; }
    public BigDecimal getValor() { return valor; }
    public String getMotivo() { return motivo; }
    public Pedido getPedido() { return pedido; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
}
