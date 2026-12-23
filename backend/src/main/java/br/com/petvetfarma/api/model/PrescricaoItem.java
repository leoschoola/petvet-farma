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

/**
 * Uma linha da receita: produto do catálogo, quantidade e posologia. O balcão vê estas linhas
 * (sem o conteúdo clínico) e adiciona à venda com um toque.
 */
@Entity
@Table(name = "prescricao_item")
public class PrescricaoItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atendimento_id", nullable = false)
    private Atendimento atendimento;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    /** Retrato do nome: renomear o produto não reescreve uma receita assinada. */
    @Column(name = "produto_nome", nullable = false, length = 120)
    private String produtoNome;

    @Column(nullable = false)
    private long quantidade;

    @Column(nullable = false, length = 300)
    private String posologia;

    @Column(name = "numero_notificacao", length = 30)
    private String numeroNotificacao;

    protected PrescricaoItem() {
    }

    public PrescricaoItem(Produto produto, long quantidade, String posologia, String numeroNotificacao) {
        this.produto = produto;
        this.produtoNome = produto.getNome();
        this.quantidade = quantidade;
        this.posologia = posologia;
        this.numeroNotificacao = numeroNotificacao;
    }

    void vincular(Atendimento atendimento) {
        this.atendimento = atendimento;
    }

    public Long getId() { return id; }
    public Atendimento getAtendimento() { return atendimento; }
    public Produto getProduto() { return produto; }
    public String getProdutoNome() { return produtoNome; }
    public long getQuantidade() { return quantidade; }
    public String getPosologia() { return posologia; }
    public String getNumeroNotificacao() { return numeroNotificacao; }
}
