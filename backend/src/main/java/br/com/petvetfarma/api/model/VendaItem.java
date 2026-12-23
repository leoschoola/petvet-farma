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

/** Um produto da venda, com o preço do dia (retrato: não muda se o preço do produto mudar). */
@Entity
@Immutable
@Table(name = "venda_item")
public class VendaItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "venda_id", nullable = false)
    private Venda venda;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false)
    private long quantidade;

    @Column(name = "preco_unitario", nullable = false, precision = 12, scale = 2)
    private BigDecimal precoUnitario;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total;

    @Column(name = "receita_conferida", nullable = false)
    private boolean receitaConferida;

    /** A receita da veterinária que este item atendeu (controlado precisa). Cada receita sai uma vez só. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "prescricao_item_id")
    private PrescricaoItem prescricaoItem;

    protected VendaItem() {
    }

    VendaItem(Venda venda, Produto produto, long quantidade, BigDecimal total, boolean receitaConferida,
              PrescricaoItem prescricaoItem) {
        this.prescricaoItem = prescricaoItem;
        this.venda = venda;
        this.produto = produto;
        this.quantidade = quantidade;
        this.precoUnitario = produto.getPreco();
        this.total = total;
        this.receitaConferida = receitaConferida;
    }

    public Long getId() { return id; }
    public Venda getVenda() { return venda; }
    public Produto getProduto() { return produto; }
    public long getQuantidade() { return quantidade; }
    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public BigDecimal getTotal() { return total; }
    public boolean isReceitaConferida() { return receitaConferida; }
    public PrescricaoItem getPrescricaoItem() { return prescricaoItem; }
}
