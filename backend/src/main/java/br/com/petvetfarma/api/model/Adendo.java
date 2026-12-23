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

import java.time.LocalDateTime;

/** Correção ou complemento de um atendimento já assinado: com data, autora e CRMV. Nunca muda. */
@Entity
@Immutable
@Table(name = "atendimento_adendo")
public class Adendo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atendimento_id", nullable = false)
    private Atendimento atendimento;

    @Column(nullable = false, length = 2000)
    private String texto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "autor_id", nullable = false)
    private Usuario autor;

    @Column(nullable = false, length = 20)
    private String crmv;

    @Column(name = "criado_em", nullable = false)
    private LocalDateTime criadoEm;

    protected Adendo() {
    }

    public Adendo(Atendimento atendimento, String texto, Usuario autor, LocalDateTime agora) {
        this.atendimento = atendimento;
        this.texto = texto;
        this.autor = autor;
        this.crmv = autor.getCrmv();
        this.criadoEm = agora;
    }

    public Long getId() { return id; }
    public String getTexto() { return texto; }
    public Usuario getAutor() { return autor; }
    public String getCrmv() { return crmv; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
}
