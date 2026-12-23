package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.TermoConsentimento;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TermoRepository extends JpaRepository<TermoConsentimento, Long> {

    @EntityGraph(attributePaths = {"registradoPor"})
    List<TermoConsentimento> findByPetIdOrderByRegistradoEmDesc(Long petId);

    @EntityGraph(attributePaths = {"pet", "pet.cliente", "pet.raca", "registradoPor"})
    @Query("select t from TermoConsentimento t where t.id = :id")
    Optional<TermoConsentimento> buscarCompleto(@Param("id") Long id);

    /** Busca da aba Termos: nome do pet, nome do tutor ou começo do CPF. Parâmetros, nunca concatenação. */
    @EntityGraph(attributePaths = {"pet", "pet.cliente", "registradoPor"})
    @Query("""
            select t from TermoConsentimento t
            where lower(t.pet.nome) like lower(concat('%', :busca, '%'))
               or lower(t.pet.cliente.nome) like lower(concat('%', :busca, '%'))
               or (:cpf <> '' and t.pet.cliente.cpf like concat(:cpf, '%'))
            order by t.registradoEm desc""")
    List<TermoConsentimento> buscar(@Param("busca") String busca, @Param("cpf") String cpf, Pageable pagina);
}
