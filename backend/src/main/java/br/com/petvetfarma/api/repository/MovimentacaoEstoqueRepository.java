package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.MovimentacaoEstoque;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface MovimentacaoEstoqueRepository extends JpaRepository<MovimentacaoEstoque, Long> {

    @EntityGraph(attributePaths = {"lote", "usuario"})
    List<MovimentacaoEstoque> findByProdutoIdOrderByCriadoEmDescIdDesc(Long produtoId, Pageable pagina);

    /** Saídas de um pedido, para devolver cada quantidade ao mesmo lote de onde saiu. */
    @EntityGraph(attributePaths = {"lote", "lote.produto"})
    @Query("select m from MovimentacaoEstoque m where m.pedido.id = :pedidoId and m.tipo = br.com.petvetfarma.api.model.TipoMovimentacao.PEDIDO order by m.id")
    List<MovimentacaoEstoque> saidasDoPedido(@Param("pedidoId") Long pedidoId);

    @Query("select coalesce(sum(m.quantidade), 0) from MovimentacaoEstoque m where m.produto.id = :produtoId")
    long somaDoProduto(@Param("produtoId") Long produtoId);
}
