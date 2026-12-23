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

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Uma dose aplicada (na loja ou fora dela). A carteira de vacinas é a lista destas linhas. */
@Entity
@Immutable
@Table(name = "vacina_aplicada")
public class VacinaAplicada {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "pet_id", nullable = false)
    private Pet pet;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 15)
    private TipoVacina tipo;

    /** Cópia de {@link TipoVacina#getGrupo()}, para a consulta de lembretes comparar no banco. */
    @Column(nullable = false, length = 25)
    private String grupo;

    @Column(name = "aplicada_em", nullable = false)
    private LocalDate aplicadaEm;

    @Column(name = "proxima_dose")
    private LocalDate proximaDose;

    @Column(length = 40)
    private String lote;

    @Column(name = "na_loja", nullable = false)
    private boolean naLoja;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registrado_por", nullable = false)
    private Usuario registradoPor;

    @Column(name = "registrado_em", nullable = false)
    private LocalDateTime registradoEm;

    protected VacinaAplicada() {
    }

    public VacinaAplicada(Pet pet, TipoVacina tipo, LocalDate aplicadaEm, LocalDate proximaDose, String lote,
                          boolean naLoja, Usuario registradoPor, LocalDateTime agora) {
        this.pet = pet;
        this.tipo = tipo;
        this.grupo = tipo.getGrupo();
        this.aplicadaEm = aplicadaEm;
        this.proximaDose = proximaDose;
        this.lote = lote;
        this.naLoja = naLoja;
        this.registradoPor = registradoPor;
        this.registradoEm = agora;
    }

    public Long getId() { return id; }
    public Pet getPet() { return pet; }
    public TipoVacina getTipo() { return tipo; }
    public LocalDate getAplicadaEm() { return aplicadaEm; }
    public LocalDate getProximaDose() { return proximaDose; }
    public String getLote() { return lote; }
    public boolean isNaLoja() { return naLoja; }
    public Usuario getRegistradoPor() { return registradoPor; }
    public LocalDateTime getRegistradoEm() { return registradoEm; }
}
