package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Pedido;
import br.com.petvetfarma.api.model.StatusPedido;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PedidoRepository extends JpaRepository<Pedido, Long> {

    @EntityGraph(attributePaths = {"cliente", "itens", "itens.produto"})
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> buscarCompleto(@Param("id") Long id);

    /** Trava o pedido para mudar o status: cancelar e avançar ao mesmo tempo não podem passar os dois. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Pedido p where p.id = :id")
    Optional<Pedido> travar(@Param("id") Long id);

    @EntityGraph(attributePaths = {"cliente"})
    List<Pedido> findByClienteIdOrderByCriadoEmDescIdDesc(Long clienteId);

    @EntityGraph(attributePaths = {"cliente"})
    List<Pedido> findByStatusInOrderByCriadoEmAscIdAsc(Collection<StatusPedido> status);

    @EntityGraph(attributePaths = {"cliente"})
    List<Pedido> findAllByOrderByCriadoEmDescIdDesc(Pageable pagina);

    /** Reservas que passaram do dia da retirada sem o cliente aparecer. */
    @Query("select p.id from Pedido p where p.status = br.com.petvetfarma.api.model.StatusPedido.RESERVADO and p.dataRetirada < :hoje")
    List<Long> reservasVencidas(@Param("hoje") LocalDate hoje);

    /** Recebimentos de retirada no caixa, no mesmo formato do resumo das vendas. */
    @Query("""
            select p.retiradaForma as forma, count(p) as quantidade, sum(p.retiradaValor) as total,
                   sum(p.retiradaTaxaValor) as taxas
            from Pedido p where p.retiradaCaixa.id = :caixaId group by p.retiradaForma
            """)
    List<VendaRepository.ResumoPorForma> resumirRetiradasPorForma(@Param("caixaId") Long caixaId);

    /** "Comprar de novo": produtos dos pedidos do cliente que não foram cancelados nem expirados. */
    @Query("""
            select i.produto.id as produtoId, max(p.criadoEm) as ultima, count(i) as vezes
            from PedidoItem i join i.pedido p
            where p.cliente.id = :clienteId
              and p.status not in (br.com.petvetfarma.api.model.StatusPedido.CANCELADO,
                                   br.com.petvetfarma.api.model.StatusPedido.EXPIRADO)
            group by i.produto.id
            """)
    List<Recompra> recompraDosPedidos(@Param("clienteId") Long clienteId);

    interface Recompra {
        Long getProdutoId();
        LocalDateTime getUltima();
        Long getVezes();
    }
}
