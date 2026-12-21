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

/**
 * Uma linha do livro-razão de estoque. Sem setters e marcada {@code @Immutable}: o Hibernate
 * nunca gera UPDATE para ela. No banco, um trigger recusa UPDATE e DELETE.
 *
 * <p>O construtor é a única forma de criar, e ele também aplica a quantidade no lote:
 * não existe movimentação sem efeito no saldo, nem saldo mudado sem movimentação.</p>
 */
@Entity
@Immutable
@Table(name = "movimentacao_estoque")
public class MovimentacaoEstoque {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lote_id", nullable = false)
    private Lote lote;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoMovimentacao tipo;

    @Column(nullable = false)
    private long quantidade;

    @Column(name = "custo_unitario", precision = 12, scale = 2)
    private BigDecimal custoUnitario;

    @Column(length = 200)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    /** Só nas movimentações do tipo VENDA (o banco confere com CHECK). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "venda_id")
    private Venda venda;

    /** Só nas movimentações PEDIDO e DEVOLUCAO_PEDIDO (o banco confere com CHECK). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pedido_id")
    private Pedido pedido;

    protected MovimentacaoEstoque() {
    }

    /**
     * @param quantidade sempre positiva; o sinal vem do tipo (entrada soma, saída subtrai)
     */
    public MovimentacaoEstoque(Lote lote, TipoMovimentacao tipo, long quantidade, BigDecimal custoUnitario,
                               String motivo, Usuario usuario, LocalDateTime criadoEm) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva");
        }
        if (tipo == TipoMovimentacao.VENDA || tipo == TipoMovimentacao.PEDIDO || tipo == TipoMovimentacao.DEVOLUCAO_PEDIDO) {
            throw new IllegalArgumentException("movimentação de venda ou pedido tem fábrica própria (daVenda, doPedido)");
        }
        this.lote = lote;
        this.produto = lote.getProduto();
        this.tipo = tipo;
        this.quantidade = tipo.isEntrada() ? quantidade : -quantidade;
        this.custoUnitario = custoUnitario;
        this.motivo = motivo;
        this.usuario = usuario;
        this.criadoEm = criadoEm;
        lote.aplicar(this.quantidade);
    }

    /** Saída de estoque causada por uma venda do balcão. */
    public static MovimentacaoEstoque daVenda(Lote lote, long quantidade, Venda venda, Usuario usuario,
                                              LocalDateTime criadoEm) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva");
        }
        MovimentacaoEstoque m = new MovimentacaoEstoque();
        m.lote = lote;
        m.produto = lote.getProduto();
        m.tipo = TipoMovimentacao.VENDA;
        m.quantidade = -quantidade;
        m.motivo = "venda #" + venda.getId();
        m.usuario = usuario;
        m.criadoEm = criadoEm;
        m.venda = venda;
        lote.aplicar(m.quantidade);
        return m;
    }

    /** Saída (reserva/pedido online) ou devolução (pedido cancelado ou expirado) ligada ao pedido. */
    public static MovimentacaoEstoque doPedido(Lote lote, long quantidade, Pedido pedido, boolean devolucao,
                                               Usuario usuario, LocalDateTime criadoEm) {
        if (quantidade <= 0) {
            throw new IllegalArgumentException("quantidade deve ser positiva");
        }
        MovimentacaoEstoque m = new MovimentacaoEstoque();
        m.lote = lote;
        m.produto = lote.getProduto();
        m.tipo = devolucao ? TipoMovimentacao.DEVOLUCAO_PEDIDO : TipoMovimentacao.PEDIDO;
        m.quantidade = devolucao ? quantidade : -quantidade;
        m.motivo = (devolucao ? "devolução do pedido #" : "pedido #") + pedido.getId();
        m.usuario = usuario;
        m.criadoEm = criadoEm;
        m.pedido = pedido;
        lote.aplicar(m.quantidade);
        return m;
    }

    public Long getId() { return id; }
    public Produto getProduto() { return produto; }
    public Lote getLote() { return lote; }
    public TipoMovimentacao getTipo() { return tipo; }
    public long getQuantidade() { return quantidade; }
    public BigDecimal getCustoUnitario() { return custoUnitario; }
    public String getMotivo() { return motivo; }
    public Usuario getUsuario() { return usuario; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
    public Venda getVenda() { return venda; }
    public Pedido getPedido() { return pedido; }
}
