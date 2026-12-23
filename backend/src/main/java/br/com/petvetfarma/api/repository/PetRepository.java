package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Pet;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface PetRepository extends JpaRepository<Pet, Long> {

    /**
     * {@code @EntityGraph} busca a raça no mesmo SELECT (JOIN). Sem isso, listar 5 pets e ler
     * a raça de cada um faria 1 + 5 consultas: o famoso problema N+1.
     */
    @EntityGraph(attributePaths = "raca")
    List<Pet> findByClienteIdAndAtivoTrueOrderByNomeAsc(Long clienteId);

    /**
     * Busca da clínica: nome do pet, nome do tutor ou começo do CPF do tutor (sempre por parâmetro).
     * Pets de cadastro anonimizado continuam achados pelo nome: o prontuário precisa ser guardado por 5 anos.
     */
    @EntityGraph(attributePaths = {"raca", "cliente"})
    @Query("""
            select p from Pet p
            where (p.ativo = true or p.cliente.anonimizadoEm is not null) and (lower(p.nome) like lower(concat('%', :busca, '%'))
               or lower(p.cliente.nome) like lower(concat('%', :busca, '%'))
               or (:cpf <> '' and p.cliente.cpf like concat(:cpf, '%')))
            order by p.nome""")
    List<Pet> buscarNaClinica(@Param("busca") String busca, @Param("cpf") String cpf, Pageable pagina);

    @EntityGraph(attributePaths = {"raca", "cliente"})
    @Query("select p from Pet p where p.id = :id")
    Optional<Pet> buscarComTutor(@Param("id") Long id);
}
