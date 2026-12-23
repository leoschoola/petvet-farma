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

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "lote")
public class Lote {

    /** Lote usado quando o produto não controla validade. */
    public static final String SEM_LOTE = "SEM-LOTE";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @Column(nullable = false, length = 40)
    private String codigo;

    private LocalDate validade;

    @Column(name = "quantidade_atual", nullable = false)
    private long quantidadeAtual;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected Lote() {
    }

    public Lote(Produto produto, String codigo, LocalDate validade) {
        this.produto = produto;
        this.codigo = codigo;
        this.validade = validade;
        this.criadoEm = LocalDateTime.now();
    }

    /**
     * Só o EstoqueService chama, sempre junto de uma nova movimentação.
     * A checagem aqui é a segunda defesa; a primeira é o service, e a última é o CHECK do banco.
     */
    void aplicar(long quantidade) {
        if (quantidadeAtual + quantidade < 0) {
            throw new IllegalStateException("lote ficaria negativo");
        }
        this.quantidadeAtual += quantidade;
    }

    public Long getId() { return id; }
    public Produto getProduto() { return produto; }
    public String getCodigo() { return codigo; }
    public LocalDate getValidade() { return validade; }
    public long getQuantidadeAtual() { return quantidadeAtual; }

    /** Só para testes unitários. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
