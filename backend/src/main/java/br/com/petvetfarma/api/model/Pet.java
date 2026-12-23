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
import org.hibernate.annotations.DynamicUpdate;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Grava só as colunas que mudaram: editar o nome ao mesmo tempo que o pet é arquivado não o reativa.
@DynamicUpdate
@Entity
@Table(name = "pet")
public class Pet {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Muitos pets para um cliente. LAZY evita buscar o tutor toda vez que se lê um pet.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cliente_id", nullable = false)
    private Cliente cliente;

    @Column(nullable = false, length = 60)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private Especie especie;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "raca_id", nullable = false)
    private Raca raca;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 5)
    private Sexo sexo;

    @Column(name = "data_nascimento", nullable = false)
    private LocalDate dataNascimento;

    @Column(nullable = false)
    private boolean castrado;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected Pet() {
    }

    public Pet(Cliente cliente, String nome, Raca raca, Sexo sexo, LocalDate dataNascimento, boolean castrado) {
        this.cliente = cliente;
        this.criadoEm = LocalDateTime.now();
        atualizar(nome, raca, sexo, dataNascimento, castrado);
    }

    /** A espécie vem sempre da raça: assim não existe "gato da raça Labrador". */
    public void atualizar(String nome, Raca raca, Sexo sexo, LocalDate dataNascimento, boolean castrado) {
        this.nome = nome;
        this.raca = raca;
        this.especie = raca.getEspecie();
        this.sexo = sexo;
        this.dataNascimento = dataNascimento;
        this.castrado = castrado;
    }

    public void desativar() {
        this.ativo = false;
    }

    public Long getId() { return id; }
    public Cliente getCliente() { return cliente; }
    public String getNome() { return nome; }
    public Especie getEspecie() { return especie; }
    public Raca getRaca() { return raca; }
    public Sexo getSexo() { return sexo; }
    public LocalDate getDataNascimento() { return dataNascimento; }
    public boolean isCastrado() { return castrado; }
    public boolean isAtivo() { return ativo; }

    /** Só para testes unitários. */
    public void definirIdParaTeste(Long id) { this.id = id; }
}
