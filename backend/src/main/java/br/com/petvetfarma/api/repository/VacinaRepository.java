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
     * (se já tomou o reforço, a dose antiga não aparece). O "not exists" é uma subconsulta correlacionada.
     */
    @EntityGraph(attributePaths = {"pet", "pet.cliente"})
    @Query("""
            select v from VacinaAplicada v
            where v.proximaDose is not null and v.proximaDose <= :ate and v.pet.ativo = true
              and not exists (select 1 from VacinaAplicada w where w.pet = v.pet and w.tipo = v.tipo
                              and (w.aplicadaEm > v.aplicadaEm or (w.aplicadaEm = v.aplicadaEm and w.id > v.id)))
            order by v.proximaDose, v.id""")
    List<VacinaAplicada> proximasAte(@Param("ate") LocalDate ate);
}
