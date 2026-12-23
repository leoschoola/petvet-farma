package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.LocalDateTime;

/**
 * O topo fixo da ficha do pet (gap P2): alergias, problemas ativos, uso contínuo e pendências.
 * Assim a veterinária que nunca viu o pet sabe o essencial antes de ler o histórico.
 */
@Entity
@Table(name = "ficha_clinica")
public class FichaClinica {

    @Id
    @Column(name = "pet_id")
    private Long petId;

    @Column(length = 500)
    private String alergias;

    @Column(name = "problemas_ativos", length = 500)
    private String problemasAtivos;

    @Column(name = "uso_continuo", length = 500)
    private String usoContinuo;

    @Column(length = 500)
    private String pendencias;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "atualizado_por", nullable = false)
    private Usuario atualizadoPor;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    /** Nula até o primeiro salvamento: é assim que o Spring Data sabe que a ficha é nova. */
    @Version
    @Column(nullable = false)
    private Long versao;

    protected FichaClinica() {
    }

    public FichaClinica(Long petId) {
        this.petId = petId;
    }

    public void atualizar(String alergias, String problemasAtivos, String usoContinuo, String pendencias,
                          Usuario quem, LocalDateTime agora) {
        this.alergias = alergias;
        this.problemasAtivos = problemasAtivos;
        this.usoContinuo = usoContinuo;
        this.pendencias = pendencias;
        this.atualizadoPor = quem;
        this.atualizadoEm = agora;
    }

    public Long getVersao() { return versao; }
    public Long getPetId() { return petId; }
    public String getAlergias() { return alergias; }
    public String getProblemasAtivos() { return problemasAtivos; }
    public String getUsoContinuo() { return usoContinuo; }
    public String getPendencias() { return pendencias; }
    public Usuario getAtualizadoPor() { return atualizadoPor; }
    public LocalDateTime getAtualizadoEm() { return atualizadoEm; }
}
