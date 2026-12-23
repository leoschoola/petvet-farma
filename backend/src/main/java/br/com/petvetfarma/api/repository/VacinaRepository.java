package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.VacinaAplicada;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface VacinaRepository extends JpaRepository<VacinaAplicada, Long> {

    @EntityGraph(attributePaths = {"registradoPor"})
    List<VacinaAplicada> findByPetIdOrderByAplicadaEmDescIdDesc(Long petId);

    /**
     * Próximas doses até uma data: só a dose MAIS RECENTE de cada vacina de cada pet conta
     * ou do mesmo grupo, como V8 e V10 (se já tomou o reforço, a dose antiga não aparece). Anuladas não contam.
     * Pet com eutanásia registrada também não: ninguém deve receber lembrete de um pet que morreu.
     O "not exists" é uma subconsulta correlacionada.
     */
    @EntityGraph(attributePaths = {"pet", "pet.cliente"})
    @Query("""
            select v from VacinaAplicada v
            where v.proximaDose is not null and v.proximaDose <= :ate and v.pet.ativo = true
              and not exists (select 1 from Atendimento e where e.pet = v.pet and e.tipo = TipoAtendimento.EUTANASIA
                              and e.status = StatusAtendimento.ASSINADO)
              and not exists (select 1 from VacinaAnulacao a where a.vacinaId = v.id)
              and not exists (select 1 from VacinaAplicada w where w.pet = v.pet and w.grupo = v.grupo
                              and not exists (select 1 from VacinaAnulacao b where b.vacinaId = w.id)
                              and (w.aplicadaEm > v.aplicadaEm or (w.aplicadaEm = v.aplicadaEm and w.id > v.id)))
            order by v.proximaDose, v.id""")
    List<VacinaAplicada> proximasAte(@Param("ate") LocalDate ate);
}
