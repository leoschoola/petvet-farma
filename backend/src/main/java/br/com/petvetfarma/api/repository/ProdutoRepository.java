package br.com.petvetfarma.api.repository;

import br.com.petvetfarma.api.model.Produto;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProdutoRepository extends JpaRepository<Produto, Long> {

    /**
     * Busca o produto e TRAVA a linha até o fim da transação (SELECT ... FOR UPDATE).
     * Outra transação que pedir a mesma trava espera. Usado antes de mexer no estoque.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Produto p where p.id = :id")
    Optional<Produto> buscarParaAtualizar(@Param("id") Long id);

    /**
     * Trava vários produtos de uma vez, sempre em ordem de id. Com todo mundo travando na mesma
     * ordem, duas vendas nunca ficam esperando uma pela outra em círculo (deadlock).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Produto p where p.id in :ids order by p.id")
    List<Produto> travarEmOrdem(@Param("ids") Collection<Long> ids);

    Optional<Produto> findByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarras(String codigoBarras);

    boolean existsByCodigoBarrasAndIdNot(String codigoBarras, Long id);

    /**
     * Busca por nome ou código de barras. JPQL com parâmetros nomeados: o valor nunca é colado
     * no SQL, então não há SQL injection. O "lower(...) like" ignora maiúsculas.
     */
    @EntityGraph(attributePaths = "categoria")
    @Query("""
            select p from Produto p
            where (:somenteAtivos = false or p.ativo = true)
              and (:categoriaId is null or p.categoria.id = :categoriaId)
              and (lower(p.nome) like lower(concat('%', :busca, '%')) or p.codigoBarras = :busca)
            order by p.nome
            """)
    List<Produto> buscar(@Param("busca") String busca, @Param("categoriaId") Long categoriaId,
                         @Param("somenteAtivos") boolean somenteAtivos);
}
