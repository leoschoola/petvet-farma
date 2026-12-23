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

import java.time.LocalDateTime;

/** Termo de consentimento (anestesia, cirurgia, eutanásia). Assinado ou recusado, nunca editado. */
@Entity
@Immutable
@Table(name = "termo_consentimento")
public class TermoConsentimento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoTermo tipo;

    @Column(nullable = false, length = 200)
    private String procedimento;

    @Column(nullable = false, length = 2000)
    private String riscos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusTermo status;

    @Column(name = "responsavel_nome", nullable = false, length = 120)
    private String responsavelNome;

    @Column(length = 120)
    private String testemunha1;

    @Column(length = 120)
    private String testemunha2;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por", nullable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_em", nullable = false)
    private LocalDateTime registradoEm;

    protected TermoConsentimento() {
    }

    public TermoConsentimento(Pet pet, TipoTermo tipo, String procedimento, String riscos, StatusTermo status,
                              String responsavelNome, String testemunha1, String testemunha2, Usuario registradoPor,
                              LocalDateTime agora) {
        this.pet = pet;
        this.tipo = tipo;
        this.procedimento = procedimento;
        this.riscos = riscos;
        this.status = status;
        this.responsavelNome = responsavelNome;
        this.testemunha1 = testemunha1;
        this.testemunha2 = testemunha2;
        this.registradoPor = registradoPor;
        this.registradoEm = agora;
    }

    public Long getId() { return id; }
    public Pet getPet() { return pet; }
    public TipoTermo getTipo() { return tipo; }
    public String getProcedimento() { return procedimento; }
    public String getRiscos() { return riscos; }
    public StatusTermo getStatus() { return status; }
    public String getResponsavelNome() { return responsavelNome; }
    public String getTestemunha1() { return testemunha1; }
    public String getTestemunha2() { return testemunha2; }
    public Usuario getRegistradoPor() { return registradoPor; }
    public LocalDateTime getRegistradoEm() { return registradoEm; }
}
