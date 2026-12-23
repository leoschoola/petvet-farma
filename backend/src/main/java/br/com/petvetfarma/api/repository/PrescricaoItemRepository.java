package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.PrescricaoItem;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Set;

public interface PrescricaoItemRepository extends JpaRepository<PrescricaoItem, Long> {

    /** Receitas assinadas dos pets do cliente, para o balcão. Só a receita: o resto do prontuário fica de fora. */
    @EntityGraph(attributePaths = {"produto", "atendimento", "atendimento.pet", "atendimento.veterinario"})
    @Query("""
            select p from PrescricaoItem p
            where p.atendimento.pet.cliente.id = :clienteId
              and p.atendimento.status = br.com.petvetfarma.api.model.StatusAtendimento.ASSINADO
              and p.atendimento.assinadoEm >= :desde
            order by p.atendimento.assinadoEm desc, p.id""")
    List<PrescricaoItem> receitasDoCliente(@Param("clienteId") Long clienteId, @Param("desde") LocalDateTime desde);

    @EntityGraph(attributePaths = {"produto", "atendimento", "atendimento.pet"})
    @Query("select p from PrescricaoItem p where p.id = :id")
    java.util.Optional<PrescricaoItem> buscarCompleto(@Param("id") Long id);

    /** Quais destas receitas já saíram no balcão (cada uma sai uma vez só). */
    @Query("select vi.prescricaoItem.id from VendaItem vi where vi.prescricaoItem.id in :ids")
    Set<Long> jaVendidas(@Param("ids") Collection<Long> ids);
}
