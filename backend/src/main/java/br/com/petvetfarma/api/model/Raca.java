package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "raca")
public class Raca {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 4)
    private Especie especie;

    @Column(nullable = false, length = 80)
    private String nome;

    protected Raca() {
    }

    public Raca(Long id, Especie especie, String nome) {
        this.id = id;
        this.especie = especie;
        this.nome = nome;
    }

    public Long getId() { return id; }
    public Especie getEspecie() { return especie; }
    public String getNome() { return nome; }
}
