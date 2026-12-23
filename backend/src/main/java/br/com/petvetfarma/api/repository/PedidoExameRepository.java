package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.PedidoExame;
import br.com.petvetfarma.api.model.StatusExame;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PedidoExameRepository extends JpaRepository<PedidoExame, Long> {

    /** Só exames de atendimento ASSINADO chegam ao dono: rascunho ainda pode mudar. */
    @EntityGraph(attributePaths = {"atendimento", "atendimento.pet", "exameTipo", "parceiroIndicado", "parceiro"})
    @Query("""
            select e from PedidoExame e
            where e.status = :status and e.atendimento.status = br.com.petvetfarma.api.model.StatusAtendimento.ASSINADO
            order by e.atendimento.assinadoEm desc""")
    List<PedidoExame> listarPorStatus(@Param("status") StatusExame status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @EntityGraph(attributePaths = {"atendimento", "atendimento.pet", "exameTipo", "parceiroIndicado"})
    @Query("select e from PedidoExame e where e.id = :id")
    Optional<PedidoExame> travar(@Param("id") Long id);

    @EntityGraph(attributePaths = {"atendimento", "exameTipo", "parceiro"})
    @Query("""
            select e from PedidoExame e
            where e.status = br.com.petvetfarma.api.model.StatusExame.CONFERIDO
              and e.atendimento.assinadoEm >= :de and e.atendimento.assinadoEm < :ate""")
    List<PedidoExame> conferidosEntre(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate);
}
