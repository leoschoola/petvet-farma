package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Clínica parceira que faz ultrassom, raio-X e afins. O dono cadastra. */
@Entity
@Table(name = "parceiro_exame")
public class ParceiroExame {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    @Column(length = 11)
    private String telefone;

    @Column(nullable = false)
    private boolean ativo = true;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected ParceiroExame() {
    }

    public ParceiroExame(String nome, String telefone, LocalDateTime agora) {
        this.nome = nome;
        this.telefone = telefone;
        this.criadoEm = agora;
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getTelefone() { return telefone; }
    public boolean isAtivo() { return ativo; }
}
