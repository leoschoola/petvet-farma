package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** Categorias fixas, criadas pela migração V3. */
@Entity
@Table(name = "categoria")
public class Categoria {

    @Id
    private Long id;

    @Column(nullable = false, length = 60)
    private String nome;

    protected Categoria() {
    }

    public Long getId() { return id; }
    public String getNome() { return nome; }
}
