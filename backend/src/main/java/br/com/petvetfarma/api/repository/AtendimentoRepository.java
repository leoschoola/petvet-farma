package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Atendimento;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AtendimentoRepository extends JpaRepository<Atendimento, Long> {

    @EntityGraph(attributePaths = {"pet", "pet.cliente", "pet.raca", "veterinario", "termo"})
    @Query("select a from Atendimento a where a.id = :id")
    Optional<Atendimento> buscarCompleto(@Param("id") Long id);

    /** Cada termo serve para um atendimento só. */
    boolean existsByTermoIdAndIdNot(Long termoId, Long atendimentoId);

    @EntityGraph(attributePaths = {"veterinario"})
    List<Atendimento> findByPetIdOrderByIniciadoEmDesc(Long petId);

    @EntityGraph(attributePaths = {"pet", "pet.cliente"})
    @Query("""
            select a from Atendimento a where a.veterinario.id = :vetId
            and a.status = br.com.petvetfarma.api.model.StatusAtendimento.RASCUNHO order by a.iniciadoEm desc""")
    List<Atendimento> rascunhosDe(@Param("vetId") Long vetId);
}
