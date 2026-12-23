package br.com.petvetfarma.api.model;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Venda do balcão. Imutável (decisão 0005): guarda o retrato dos valores do momento.
 * Os valores chegam prontos do {@code CalculoVenda}; a entidade só os registra.
 */
@Entity
@Immutable
@Table(name = "venda")
public class Venda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "caixa_id", nullable = false)
    private Caixa caixa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cliente_id")
    private Cliente cliente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vendedor_id", nullable = false)
    private Usuario vendedor;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal desconto;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Enumerated(EnumType.STRING)
    @Column(name = "forma_pagamento", nullable = false, length = 10)
    private FormaPagamento formaPagamento;

    @Column(nullable = false)
    private short parcelas;

    @Column(name = "valor_recebido", precision = 12, scale = 2)
    private BigDecimal valorRecebido;

    @Column(precision = 12, scale = 2)
    private BigDecimal troco;

    @Column(name = "taxa_percentual", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxaPercentual;

    @Column(name = "taxa_valor", nullable = false, precision = 12, scale = 2)
    private BigDecimal taxaValor;

    @OneToMany(mappedBy = "venda", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<VendaItem> itens = new ArrayList<>();

    protected Venda() {
    }

    public Venda(Caixa caixa, Cliente cliente, Usuario vendedor, LocalDateTime criadoEm, CalculoVenda.Resultado r,
                 FormaPagamento formaPagamento, int parcelas, BigDecimal taxaPercentual) {
        this.caixa = caixa;
        this.cliente = cliente;
        this.vendedor = vendedor;
        this.criadoEm = criadoEm;
        this.subtotal = r.subtotal();
        this.desconto = r.desconto();
        this.total = r.total();
        this.formaPagamento = formaPagamento;
        this.parcelas = (short) parcelas;
        this.valorRecebido = r.valorRecebido();
        this.troco = r.troco();
        this.taxaPercentual = taxaPercentual;
        this.taxaValor = r.taxa();
    }

    /** Só antes de salvar: depois de gravada a venda não muda. */
    public void adicionarItem(Produto produto, long quantidade, BigDecimal total, boolean receitaConferida) {
        adicionarItem(produto, quantidade, total, receitaConferida, null);
    }

    public void adicionarItem(Produto produto, long quantidade, BigDecimal total, boolean receitaConferida,
                              PrescricaoItem prescricaoItem) {
        if (id != null) {
            throw new IllegalStateException("venda já gravada");
        }
        itens.add(new VendaItem(this, produto, quantidade, total, receitaConferida, prescricaoItem));
    }

    public Long getId() { return id; }
    public Caixa getCaixa() { return caixa; }
    public Cliente getCliente() { return cliente; }
    public Usuario getVendedor() { return vendedor; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getDesconto() { return desconto; }
    public BigDecimal getTotal() { return total; }
    public FormaPagamento getFormaPagamento() { return formaPagamento; }
    public int getParcelas() { return parcelas; }
    public BigDecimal getValorRecebido() { return valorRecebido; }
    public BigDecimal getTroco() { return troco; }
    public BigDecimal getTaxaPercentual() { return taxaPercentual; }
    public BigDecimal getTaxaValor() { return taxaValor; }
    public List<VendaItem> getItens() { return Collections.unmodifiableList(itens); }

    /** Só para testes de unidade. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
