package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Pet;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PetRepository extends JpaRepository<Pet, Long> {

    /**
     * {@code @EntityGraph} busca a raça no mesmo SELECT (JOIN). Sem isso, listar 5 pets e ler
     * a raça de cada um faria 1 + 5 consultas: o famoso problema N+1.
     */
    @EntityGraph(attributePaths = "raca")
    List<Pet> findByClienteIdAndAtivoTrueOrderByNomeAsc(Long clienteId);
}
