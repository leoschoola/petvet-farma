package br.com.petvetfarma.api.model;

import br.com.petvetfarma.api.exception.RegraNegocioException;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pedido da loja online (decisão 0006). Diferente da venda do balcão, ele tem vida: muda de status
 * até chegar num estado final. Os itens e a linha do tempo, esses sim, nunca mudam.
 */
@Entity
@Table(name = "pedido")
public class Pedido {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoPedido tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusPedido status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal frete;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(precision = 12, scale = 2)
    private BigDecimal sinal;

    @Column(name = "credito_usado", nullable = false, precision = 12, scale = 2)
    private BigDecimal creditoUsado;

    @Column(name = "pago_online", nullable = false, precision = 12, scale = 2)
    private BigDecimal pagoOnline;

    @Enumerated(EnumType.STRING)
    @Column(name = "metodo_online", length = 10)
    private MetodoPagamentoOnline metodoOnline;

    @Column(name = "cobranca_id", length = 60)
    private String cobrancaId;

    @Column(name = "data_retirada")
    private LocalDate dataRetirada;

    @Column(name = "endereco_entrega", length = 300)
    private String enderecoEntrega;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "retirada_caixa_id")
    private Caixa retiradaCaixa;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "retirada_por")
    private Usuario retiradaPor;

    @Column(name = "retirada_em")
    private LocalDateTime retiradaEm;

    @Enumerated(EnumType.STRING)
    @Column(name = "retirada_forma", length = 10)
    private FormaPagamento retiradaForma;

    @Column(name = "retirada_parcelas")
    private Short retiradaParcelas;

    @Column(name = "retirada_valor", precision = 12, scale = 2)
    private BigDecimal retiradaValor;

    @Column(name = "retirada_recebido", precision = 12, scale = 2)
    private BigDecimal retiradaRecebido;

    @Column(name = "retirada_troco", precision = 12, scale = 2)
    private BigDecimal retiradaTroco;

    @Column(name = "retirada_taxa_percentual", precision = 5, scale = 2)
    private BigDecimal retiradaTaxaPercentual;

    @Column(name = "retirada_taxa_valor", precision = 12, scale = 2)
    private BigDecimal retiradaTaxaValor;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.PERSIST)
    @OrderBy("id")
    private List<PedidoItem> itens = new ArrayList<>();

    @OneToMany(mappedBy = "pedido", cascade = CascadeType.PERSIST)
    @OrderBy("criadoEm, id")
    private List<PedidoEvento> eventos = new ArrayList<>();

    protected Pedido() {
    }

    public Pedido(Cliente cliente, TipoPedido tipo, CalculoPedido.Resultado contas, LocalDate dataRetirada,
                  String enderecoEntrega, MetodoPagamentoOnline metodoOnline, String cobrancaId, LocalDateTime agora) {
        this.cliente = cliente;
        this.tipo = tipo;
        this.status = StatusPedido.inicial(tipo);
        this.subtotal = contas.subtotal();
        this.frete = contas.frete();
        this.total = contas.total();
        this.sinal = tipo == TipoPedido.RETIRADA ? contas.devidoAgora() : null;
        this.creditoUsado = contas.creditoUsado();
        this.pagoOnline = contas.pagarOnline();
        this.metodoOnline = contas.pagarOnline().signum() > 0 ? metodoOnline : null;
        this.cobrancaId = contas.pagarOnline().signum() > 0 ? cobrancaId : null;
        this.dataRetirada = dataRetirada;
        this.enderecoEntrega = enderecoEntrega;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
        this.eventos.add(new PedidoEvento(this, this.status, null, agora));
    }

    public void adicionarItem(Produto produto, long quantidade, BigDecimal totalDoItem) {
        itens.add(new PedidoItem(this, produto, quantidade, totalDoItem));
    }

    /** Muda o status seguindo a máquina de estados e registra o evento na linha do tempo. */
    public void mudarStatus(StatusPedido novo, Usuario quem, LocalDateTime agora) {
        if (!status.podeIrPara(novo)) {
            throw new RegraNegocioException("o pedido está " + status.getDescricao() + " e não pode ir para "
                    + novo.getDescricao());
        }
        this.status = novo;
        this.atualizadoEm = agora;
        this.eventos.add(new PedidoEvento(this, novo, quem, agora));
    }

    /** Cliente pagou o restante (total − sinal) no caixa do dia e levou os produtos. */
    public void registrarRetirada(Caixa caixa, Usuario quem, LocalDateTime agora, FormaPagamento forma, int parcelas,
                                  CalculoVenda.Resultado contas, BigDecimal taxaPercentual) {
        mudarStatus(StatusPedido.RETIRADO, quem, agora);
        this.retiradaCaixa = caixa;
        this.retiradaPor = quem;
        this.retiradaEm = agora;
        this.retiradaForma = forma;
        this.retiradaParcelas = (short) parcelas;
        this.retiradaValor = contas.total();
        this.retiradaRecebido = contas.valorRecebido();
        this.retiradaTroco = contas.troco();
        this.retiradaTaxaPercentual = taxaPercentual;
        this.retiradaTaxaValor = contas.taxa();
    }

    /** O que falta pagar na loja (só na retirada). */
    public BigDecimal getRestante() {
        return sinal == null ? BigDecimal.ZERO : total.subtract(sinal);
    }

    /** Tudo o que o cliente já pagou neste pedido (crédito + online + retirada). */
    public BigDecimal getPagoAteAgora() {
        return creditoUsado.add(pagoOnline).add(retiradaValor == null ? BigDecimal.ZERO : retiradaValor);
    }

    public Long getId() { return id; }
    public Cliente getCliente() { return cliente; }
    public TipoPedido getTipo() { return tipo; }
    public StatusPedido getStatus() { return status; }
    public BigDecimal getSubtotal() { return subtotal; }
    public BigDecimal getFrete() { return frete; }
    public BigDecimal getTotal() { return total; }
    public BigDecimal getSinal() { return sinal; }
    public BigDecimal getCreditoUsado() { return creditoUsado; }
    public BigDecimal getPagoOnline() { return pagoOnline; }
    public MetodoPagamentoOnline getMetodoOnline() { return metodoOnline; }
    public String getCobrancaId() { return cobrancaId; }
    public LocalDate getDataRetirada() { return dataRetirada; }
    public String getEnderecoEntrega() { return enderecoEntrega; }
    public Caixa getRetiradaCaixa() { return retiradaCaixa; }
    public LocalDateTime getRetiradaEm() { return retiradaEm; }
    public FormaPagamento getRetiradaForma() { return retiradaForma; }
    public Short getRetiradaParcelas() { return retiradaParcelas; }
    public BigDecimal getRetiradaValor() { return retiradaValor; }
    public BigDecimal getRetiradaTroco() { return retiradaTroco; }
    public BigDecimal getRetiradaTaxaValor() { return retiradaTaxaValor; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
    public List<PedidoItem> getItens() { return Collections.unmodifiableList(itens); }
    public List<PedidoEvento> getEventos() { return Collections.unmodifiableList(eventos); }

    /** Só para testes unitários. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
