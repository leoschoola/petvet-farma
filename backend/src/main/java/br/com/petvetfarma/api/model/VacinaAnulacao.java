package br.com.petvetfarma.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.Immutable;
import org.springframework.data.domain.Persistable;

import java.time.LocalDateTime;

/**
 * Registro de vacina feito por engano. A dose continua no histórico, marcada como anulada, e deixa de
 * contar nos lembretes. O id é o da própria vacina: não dá para anular duas vezes.
 */
@Entity
@Immutable
@Table(name = "vacina_anulacao")
public class VacinaAnulacao implements Persistable<Long> {

    @Id
    @Column(name = "vacina_id")
    private Long vacinaId;

    @Column(nullable = false, length = 200)
    private String motivo;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "anulada_por", nullable = false)
    private Usuario anuladaPor;

    @Column(name = "anulada_em", nullable = false)
    private LocalDateTime anuladaEm;

    protected VacinaAnulacao() {
    }

    public VacinaAnulacao(Long vacinaId, String motivo, Usuario anuladaPor, LocalDateTime agora) {
        this.vacinaId = vacinaId;
        this.motivo = motivo;
        this.anuladaPor = anuladaPor;
        this.anuladaEm = agora;
    }

    @Override
    public Long getId() { return vacinaId; }

    /** Só existe inserção: assim o save() faz INSERT direto, e uma segunda anulação esbarra na chave primária. */
    @Override
    public boolean isNew() { return true; }

    public String getMotivo() { return motivo; }
    public LocalDateTime getAnuladaEm() { return anuladaEm; }
}
