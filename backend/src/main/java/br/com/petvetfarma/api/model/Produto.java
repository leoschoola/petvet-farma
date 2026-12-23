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
import java.math.RoundingMode;
import java.time.LocalDateTime;

@Entity
@Table(name = "produto")
public class Produto {

    private static final BigDecimal GRAMAS_POR_KG = BigDecimal.valueOf(1000);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 500)
    private String descricao;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false)
    private Categoria categoria;

    @Column(name = "codigo_barras", length = 14)
    private String codigoBarras;

    @Enumerated(EnumType.STRING)
    @Column(length = 4)
    private Especie especie;

    @Enumerated(EnumType.STRING)
    @Column(name = "tipo_venda", nullable = false, length = 10)
    private TipoVenda tipoVenda;

    /** Dinheiro sempre em BigDecimal: double erra centavos (0.1 + 0.2 = 0.30000000000000004). */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal preco;

    @Column(name = "exige_receita", nullable = false)
    private boolean exigeReceita;

    @Column(name = "controla_validade", nullable = false)
    private boolean controlaValidade;

    /** Remédio controlado (Portaria MAPA 837/2025): só sai com a receita da veterinária no sistema. */
    @Column(nullable = false)
    private boolean controlado;

    @Column(name = "estoque_minimo", nullable = false)
    private long estoqueMinimo;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected Produto() {
    }

    public Produto(String nome, String descricao, Categoria categoria, String codigoBarras, Especie especie,
                   TipoVenda tipoVenda, BigDecimal preco, boolean exigeReceita, boolean controlaValidade,
                   long estoqueMinimo) {
        this.tipoVenda = tipoVenda;
        this.criadoEm = LocalDateTime.now();
        atualizar(nome, descricao, categoria, codigoBarras, especie, preco, exigeReceita, controlaValidade,
                estoqueMinimo, true);
    }

    /** O tipo de venda não muda depois do cadastro: mudaria o sentido de todo o histórico de quantidades. */
    public void atualizar(String nome, String descricao, Categoria categoria, String codigoBarras, Especie especie,
                          BigDecimal preco, boolean exigeReceita, boolean controlaValidade, long estoqueMinimo,
                          boolean ativo) {
        this.nome = nome;
        this.descricao = descricao;
        this.categoria = categoria;
        this.codigoBarras = codigoBarras;
        this.especie = especie;
        this.preco = preco;
        this.exigeReceita = exigeReceita;
        this.controlaValidade = controlaValidade;
        this.estoqueMinimo = estoqueMinimo;
        this.ativo = ativo;
    }

    /**
     * Quanto custa uma quantidade na unidade base. Regra de negócio dentro da entidade: quem tem
     * os dados (preço e tipo de venda) sabe fazer a conta.
     * Granel: preço por kg × gramas ÷ 1000, arredondado para centavos (HALF_UP, como no caixa).
     */
    public BigDecimal precoPara(long quantidade) {
        BigDecimal q = BigDecimal.valueOf(quantidade);
        if (tipoVenda == TipoVenda.GRANEL) {
            return preco.multiply(q).divide(GRAMAS_POR_KG, 2, RoundingMode.HALF_UP);
        }
        return preco.multiply(q).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getDescricao() { return descricao; }
    public Categoria getCategoria() { return categoria; }
    public String getCodigoBarras() { return codigoBarras; }
    public Especie getEspecie() { return especie; }
    public TipoVenda getTipoVenda() { return tipoVenda; }
    public BigDecimal getPreco() { return preco; }
    public boolean isExigeReceita() { return exigeReceita; }
    public boolean isControlaValidade() { return controlaValidade; }
    public boolean isControlado() { return controlado; }

    /** Controlado sempre exige receita (o banco confere também, com um CHECK). */
    public void definirControlado(boolean controlado) {
        this.controlado = controlado;
    }
    public long getEstoqueMinimo() { return estoqueMinimo; }
    public boolean isAtivo() { return ativo; }

    /** Só para testes unitários. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
